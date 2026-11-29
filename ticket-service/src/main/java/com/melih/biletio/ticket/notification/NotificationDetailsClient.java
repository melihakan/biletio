package com.melih.biletio.ticket.notification;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.melih.biletio.observability.CorrelationHttpInterceptor;
import com.melih.biletio.observability.LogContext;
import com.melih.biletio.ticket.entity.Ticket;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
@ConditionalOnProperty(name = "biletio.notification.enabled", havingValue = "true")
class NotificationDetailsClient {

    private final LogContext logContext;
    private final RestClient identityClient;
    private final RestClient eventClient;

    NotificationDetailsClient(
            @Value("${biletio.notification.service-token}") String serviceToken,
            @Value("${biletio.notification.identity-url}") String identityUrl,
            @Value("${biletio.notification.event-url}") String eventUrl,
            LogContext logContext,
            CorrelationHttpInterceptor correlationHttpInterceptor) {
        this.logContext = logContext;
        if (serviceToken.isBlank()) {
            throw new IllegalArgumentException("NOTIFICATION_SERVICE_TOKEN is required when ticket email is enabled.");
        }
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build());
        requestFactory.setReadTimeout(Duration.ofSeconds(10));
        RestClient.Builder builder = RestClient.builder().requestInterceptor(correlationHttpInterceptor)
                .requestFactory(requestFactory)
                .defaultHeader("X-Notification-Token", serviceToken);
        this.identityClient = builder.clone().baseUrl(identityUrl).build();
        this.eventClient = builder.clone().baseUrl(eventUrl).build();
    }

    TicketEmailRequest getRequest(Ticket ticket) {
        RecipientAnswer recipient = identityClient.get()
                .uri("/internal/notifications/users/{userId}", ticket.getBuyerId())
                .retrieve()
                .body(RecipientAnswer.class);
        EventAnswer eventAnswer = eventClient.get()
                .uri("/internal/notifications/events/{eventId}", ticket.getEventId())
                .retrieve()
                .body(EventAnswer.class);
        if (recipient == null || !"SUCCESS".equals(recipient.status()) || recipient.email() == null
                || eventAnswer == null || !"SUCCESS".equals(eventAnswer.status()) || eventAnswer.event() == null) {
            throw new IllegalStateException("Ticket email details could not be retrieved.");
        }
        EventDetails event = eventAnswer.event();
        return new TicketEmailRequest(
                ticket.getId(), recipient.email(), event.title(), event.location(), event.startsAt(),
                ticket.getAmountMinor(), ticket.getCurrency(), logContext.correlationId(), ticket.getBuyerId());
    }

    private record RecipientAnswer(String status, String email) {
    }

    private record EventAnswer(String status, EventDetails event) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record EventDetails(String title, String location, Instant startsAt) {
    }
}
