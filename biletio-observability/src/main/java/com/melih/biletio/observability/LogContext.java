package com.melih.biletio.observability;

import java.util.Map;
import java.util.UUID;

import org.slf4j.MDC;

public final class LogContext {

    public static final String CORRELATION_HEADER = "X-Correlation-ID";
    public static final String USER_HEADER = "userId";
    public static final String TICKET_HEADER = "ticketId";

    public Scope open(String correlationId, String userId, String ticketId) {
        Map<String, String> previous = MDC.getCopyOfContextMap();
        MDC.clear();
        MDC.put("correlationId", normalize(correlationId));
        user(userId);
        ticket(ticketId);
        return new Scope(previous);
    }

    public String normalize(String candidate) {
        if (candidate != null && candidate.length() == 36) {
            try {
                return UUID.fromString(candidate).toString();
            } catch (IllegalArgumentException ignored) {
            }
        }
        return UUID.randomUUID().toString();
    }

    public String correlationId() {
        String id = MDC.get("correlationId");
        if (id == null) {
            id = normalize(null);
            MDC.put("correlationId", id);
        }
        return id;
    }

    public String userId() {
        return MDC.get("userId");
    }

    public String ticketId() {
        return MDC.get("ticketId");
    }

    public void user(String userId) {
        if (userId != null && userId.matches("[A-Za-z0-9._@:-]{1,255}")) {
            MDC.put("userId", userId);
        }
    }

    public void ticket(String ticketId) {
        if (ticketId != null && ticketId.matches("[1-9][0-9]{0,18}")) {
            MDC.put("ticketId", ticketId);
        }
    }

    public static final class Scope implements AutoCloseable {

        private final Map<String, String> previous;

        private Scope(Map<String, String> previous) {
            this.previous = previous;
        }

        @Override
        public void close() {
            MDC.clear();
            if (previous != null) {
                MDC.setContextMap(previous);
            }
        }
    }
}
