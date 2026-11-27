package com.melih.biletio.event.messaging;

import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;

public final class CapacityMessages {

    public static final String CAPACITY_COMMANDS = "biletio.capacity.commands.v1";
    public static final String PURCHASE_RESULTS = "biletio.ticket.purchase-results.v1";

    private CapacityMessages() {
    }

    public record Command(
            UUID commandId, String type, long ticketId, long eventId, String buyerId,
            Long amountMinor, String currency) {

        public boolean isValid() {
            return commandId != null && ticketId > 0 && eventId > 0
                    && buyerId != null && !buyerId.isBlank() && buyerId.length() <= 255
                    && ("RESERVE_CAPACITY".equals(type) || "RELEASE_CAPACITY".equals(type));
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record PurchaseResult(UUID commandId, String type, long ticketId, Long amountMinor, String currency) {
    }
}
