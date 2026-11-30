package com.melih.biletio.ticket.service;

import java.util.UUID;
import java.time.Instant;

import com.melih.biletio.ticket.entity.TicketState;
import com.melih.biletio.observability.LogContext;
import com.melih.biletio.ticket.entity.Ticket;
import com.melih.biletio.ticket.entity.TicketFailureReason;
import com.melih.biletio.ticket.messaging.TicketCommandFactory;
import com.melih.biletio.ticket.messaging.TicketOutbox;
import com.melih.biletio.ticket.messaging.TicketPurchaseMessages.CommandType;
import com.melih.biletio.ticket.messaging.TicketPurchaseMessages.PurchaseResult;
import com.melih.biletio.ticket.messaging.TicketPurchaseMessages.ResultType;
import org.springframework.beans.factory.annotation.Value;
import com.melih.biletio.ticket.repository.TicketRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TicketPurchaseSaga {

    private final long reservationSeconds;
    private final TicketCommandFactory ticketCommandFactory;
    private final LogContext logContext;
    private final TicketRepository ticketRepository;
    private final TicketOutbox ticketOutbox;

    public TicketPurchaseSaga(
            TicketRepository ticketRepository,
            TicketOutbox ticketOutbox,
            LogContext logContext,
            TicketCommandFactory ticketCommandFactory,
            @Value("${biletio.ticket.reservation-seconds:300}") long reservationSeconds) {
        this.reservationSeconds = reservationSeconds;
        this.ticketCommandFactory = ticketCommandFactory;
        this.logContext = logContext;
        this.ticketRepository = ticketRepository;
        this.ticketOutbox = ticketOutbox;
    }

    @Transactional
    public void handle(PurchaseResult result) {
        Ticket ticket = ticketRepository.lockTicket(result.ticketId()).orElse(null);
        if (ticket == null || !result.commandId().equals(ticket.getPendingCommandId())
                || !result.type().appliesTo(ticket.getState())) {
            return;
        }

        logContext.user(ticket.getBuyerId());
        logContext.ticket(ticket.getId().toString());
        if (result.type() != ResultType.CAPACITY_RELEASED
                && ticket.hasExpired()) {
            release(ticket, TicketFailureReason.RESERVATION_EXPIRED);
            return;
        }
        switch (result.type()) {
            case CAPACITY_RESERVED -> {
                ticket.awaitPayment(UUID.randomUUID(), result.amountMinor(), result.currency(),
                        Instant.now().plusSeconds(reservationSeconds));
                ticketOutbox.enqueue(ticketCommandFactory.forTicket(CommandType.CHARGE_PAYMENT, ticket));
            }
            case CAPACITY_REJECTED -> ticket.fail(TicketFailureReason.CAPACITY_REJECTED);
            case PAYMENT_SUCCEEDED -> {
                ticket.confirm();
                ticketOutbox.enqueueConfirmation(ticket.getId());
            }
            case PAYMENT_FAILED -> release(ticket, TicketFailureReason.PAYMENT_FAILED);
            case CAPACITY_RELEASED -> ticket.fail(ticket.getReleaseReason());
        }
    }

    @Transactional
    public void expire(long ticketId) {
        Ticket ticket = ticketRepository.lockTicket(ticketId).orElse(null);
        if (ticket != null && (ticket.getState() == TicketState.PENDING_RESERVATION
                || ticket.getState() == TicketState.PENDING_PAYMENT) && ticket.hasExpired()) {
            logContext.user(ticket.getBuyerId());
            logContext.ticket(ticket.getId().toString());
            release(ticket, TicketFailureReason.RESERVATION_EXPIRED);
        }
    }

    private void release(Ticket ticket, TicketFailureReason reason) {
        ticket.awaitCapacityRelease(UUID.randomUUID(), reason);
        ticketOutbox.enqueue(ticketCommandFactory.forTicket(CommandType.CANCEL_PAYMENT, ticket));
        ticketOutbox.enqueue(ticketCommandFactory.forTicket(CommandType.RELEASE_CAPACITY, ticket));
    }
}
