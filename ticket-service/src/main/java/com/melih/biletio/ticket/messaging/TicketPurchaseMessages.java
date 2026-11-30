package com.melih.biletio.ticket.messaging;

import java.util.UUID;
import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.melih.biletio.ticket.entity.TicketState;

public final class TicketPurchaseMessages {

    public static final String CAPACITY_COMMANDS = "biletio.capacity.commands.v1";
    public static final String PAYMENT_COMMANDS = "biletio.payment.commands.v1";
    public static final String PURCHASE_RESULTS = "biletio.ticket.purchase-results.v1";
    public static final String TICKET_CONFIRMED = "biletio.ticket.confirmed.v1";

    private TicketPurchaseMessages() {
    }

    public record Confirmation(String type, long ticketId) {
    }

    public enum CommandType {
        RESERVE_CAPACITY,
        CHARGE_PAYMENT,
        CANCEL_PAYMENT,
        RELEASE_CAPACITY
    }

    public enum ResultType {
        CAPACITY_RESERVED(TicketState.PENDING_RESERVATION),
        CAPACITY_REJECTED(TicketState.PENDING_RESERVATION),
        PAYMENT_SUCCEEDED(TicketState.PENDING_PAYMENT),
        PAYMENT_FAILED(TicketState.PENDING_PAYMENT),
        CAPACITY_RELEASED(TicketState.RELEASING_CAPACITY);

        private final TicketState expectedState;

        ResultType(TicketState expectedState) {
            this.expectedState = expectedState;
        }

        public boolean appliesTo(TicketState state) {
            return state == expectedState;
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Command(
            UUID commandId,
            CommandType type,
            long ticketId,
            long eventId,
            String buyerId,
            Long amountMinor,
            String currency,
            Instant expiresAt) {
    }

    public record PurchaseResult(UUID commandId, ResultType type, long ticketId, Long amountMinor, String currency) {

        public boolean isValid() {
            if (commandId == null || type == null || ticketId < 1) {
                return false;
            }
            return type != ResultType.CAPACITY_RESERVED
                    || (amountMinor != null && amountMinor >= 0 && currency != null && currency.matches("[A-Z]{3}"));
        }
    }
}
