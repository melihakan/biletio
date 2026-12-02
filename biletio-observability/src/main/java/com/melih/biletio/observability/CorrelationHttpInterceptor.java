package com.melih.biletio.observability;

import java.io.IOException;

import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

public class CorrelationHttpInterceptor implements ClientHttpRequestInterceptor {

    private final LogContext logContext;

    public CorrelationHttpInterceptor(LogContext logContext) {
        this.logContext = logContext;
    }

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution)
            throws IOException {
        request.getHeaders().set(LogContext.CORRELATION_HEADER, logContext.correlationId());
        return execution.execute(request, body);
    }
}
