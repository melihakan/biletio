package com.melih.biletio.ticket.notification;


import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;

import com.melih.biletio.observability.CorrelationHttpInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.lambda.LambdaClient;
import software.amazon.awssdk.services.lambda.model.InvocationType;
import software.amazon.awssdk.services.lambda.model.InvokeRequest;
import software.amazon.awssdk.services.lambda.model.InvokeResponse;
import tools.jackson.databind.ObjectMapper;

@Component
@ConditionalOnProperty(name = "biletio.notification.enabled", havingValue = "true")
class TicketMailFunctionClient implements AutoCloseable {

    private final RestClient localClient;
    private final LambdaClient awsClient;
    private final URI localUrl;
    private final String functionName;
    private final ObjectMapper objectMapper;

    enum Mode {
        LOCAL,
        AWS
    }

    TicketMailFunctionClient(
            @Value("${biletio.notification.lambda-mode}") Mode mode,
            @Value("${biletio.notification.lambda-url}") URI localUrl,
            @Value("${biletio.notification.function-name}") String functionName,
            @Value("${biletio.notification.aws-region}") String awsRegion,
            @Value("${biletio.notification.aws-access-key-id}") String awsAccessKeyId,
            @Value("${biletio.notification.aws-secret-access-key}") String awsSecretAccessKey,
            ObjectMapper objectMapper,
            CorrelationHttpInterceptor correlationHttpInterceptor) {
        this.localUrl = localUrl;
        this.functionName = functionName;
        this.objectMapper = objectMapper;
        if (mode == Mode.AWS && (awsAccessKeyId.isBlank() || awsSecretAccessKey.isBlank())) {
            throw new IllegalArgumentException(
                    "AWS mode requires biletio.notification.aws-access-key-id and aws-secret-access-key.");
        }
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build());
        requestFactory.setReadTimeout(Duration.ofSeconds(90));
        this.localClient = RestClient.builder()
                .requestInterceptor(correlationHttpInterceptor)
                .requestFactory(requestFactory)
                .build();
        this.awsClient = mode == Mode.AWS ? LambdaClient.builder()
                .region(Region.of(awsRegion))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(awsAccessKeyId, awsSecretAccessKey)))
                .overrideConfiguration(ClientOverrideConfiguration.builder()
                        .apiCallTimeout(Duration.ofSeconds(90))
                        .apiCallAttemptTimeout(Duration.ofSeconds(85))
                        .build())
                .build() : null;
    }

    void send(TicketEmailRequest request) {
        SendAnswer answer;
        if (awsClient == null) {
            answer = localClient.post()
                    .uri(localUrl)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(SendAnswer.class);
        } else {
            InvokeResponse response = awsClient.invoke(InvokeRequest.builder()
                    .functionName(functionName)
                    .invocationType(InvocationType.REQUEST_RESPONSE)
                    .payload(SdkBytes.fromUtf8String(objectMapper.writeValueAsString(request)))
                    .build());
            if (response.functionError() != null || response.statusCode() != 200 || response.payload() == null) {
                throw new IllegalStateException("Ticket mail Lambda invocation failed.");
            }
            answer = objectMapper.readValue(response.payload().asUtf8String(), SendAnswer.class);
        }
        if (answer == null || !"SUCCESS".equals(answer.status()) || answer.ticketId() != request.ticketId()) {
            throw new IllegalStateException("Ticket email was not accepted by the SMTP server.");
        }
    }

    @Override
    public void close() {
        if (awsClient != null) {
            awsClient.close();
        }
    }

    private record SendAnswer(String status, long ticketId) {
    }
}
