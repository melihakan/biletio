package com.melih.biletio.ticket.service;

import java.util.UUID;

import com.melih.biletio.observability.LogContext;
import com.melih.biletio.ticket.entity.Ticket;
import com.melih.biletio.ticket.entity.TicketFailureReason;
import com.melih.biletio.ticket.messaging.TicketCommandFactory;
import com.melih.biletio.ticket.messaging.TicketOutbox;
import com.melih.biletio.ticket.messaging.TicketPurchaseMessages.CommandType;
import com.melih.biletio.ticket.messaging.TicketPurchaseMessages.PurchaseResult;
import com.melih.biletio.ticket.repository.TicketRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TicketPurchaseSaga {

    private final TicketCommandFactory ticketCommandFactory;
    private final LogContext logContext;
    private final TicketRepository ticketRepository;
    private final TicketOutbox ticketOutbox;

    public TicketPurchaseSaga(
            TicketRepository ticketRepository,
            TicketOutbox ticketOutbox,
            LogContext logContext,
            TicketCommandFactory ticketCommandFactory) {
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
        switch (result.type()) {
            case CAPACITY_RESERVED -> {
                ticket.awaitPayment(UUID.randomUUID(), result.amountMinor(), result.currency());
                ticketOutbox.enqueue(ticketCommandFactory.forTicket(CommandType.CHARGE_PAYMENT, ticket));
            }
            case CAPACITY_REJECTED -> ticket.fail(TicketFailureReason.CAPACITY_REJECTED);
            case PAYMENT_SUCCEEDED -> {
                ticket.confirm();
                ticketOutbox.enqueueConfirmation(ticket.getId());
            }
            case PAYMENT_FAILED -> {
                ticket.awaitCapacityRelease(UUID.randomUUID());
                ticketOutbox.enqueue(ticketCommandFactory.forTicket(CommandType.RELEASE_CAPACITY, ticket));
            }
            case CAPACITY_RELEASED -> ticket.fail(TicketFailureReason.PAYMENT_FAILED);
        }
    }
}
