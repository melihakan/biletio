package com.melih.biletio.ticket.notification;

import java.time.Instant;

public record TicketEmailRequest(
        long ticketId,
        String recipient,
        String eventTitle,
        String location,
        Instant startsAt,
        long amountMinor,
        String currency,
        String correlationId,
        String userId) {
}
