package com.melih.biletio.ticket.messaging;

import com.melih.biletio.ticket.entity.Ticket;
import com.melih.biletio.ticket.messaging.TicketPurchaseMessages.Command;
import com.melih.biletio.ticket.messaging.TicketPurchaseMessages.CommandType;
import org.springframework.stereotype.Component;

@Component
public class TicketCommandFactory {

    public Command forTicket(CommandType type, Ticket ticket) {
        boolean charge = type == CommandType.CHARGE_PAYMENT;
        return new Command(
                ticket.getPendingCommandId(),
                type,
                ticket.getId(),
                ticket.getEventId(),
                ticket.getBuyerId(),
                charge ? ticket.getAmountMinor() : null,
                charge ? ticket.getCurrency() : null);
    }
}
