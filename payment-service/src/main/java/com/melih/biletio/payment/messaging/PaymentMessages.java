package com.melih.biletio.payment.messaging;

import java.util.UUID;

public final class PaymentMessages {

    public static final String PAYMENT_COMMANDS = "biletio.payment.commands.v1";
    public static final String PURCHASE_RESULTS = "biletio.ticket.purchase-results.v1";

    private PaymentMessages() {
    }

    public record Command(
            UUID commandId,
            String type,
            long ticketId,
            long eventId,
            String buyerId,
            Long amountMinor,
            String currency) {

        public boolean isValid() {
            return commandId != null && "CHARGE_PAYMENT".equals(type) && ticketId > 0 && eventId > 0
                    && buyerId != null && !buyerId.isBlank() && buyerId.length() <= 255
                    && amountMinor != null && amountMinor >= 0
                    && currency != null && currency.matches("[A-Z]{3}");
        }
    }

    public record PurchaseResult(UUID commandId, String type, long ticketId, Long amountMinor, String currency) {
    }
}
