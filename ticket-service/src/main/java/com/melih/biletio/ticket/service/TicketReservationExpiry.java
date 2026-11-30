package com.melih.biletio.ticket.service;

import com.melih.biletio.ticket.repository.TicketRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class TicketReservationExpiry {

    private static final Logger logger = LoggerFactory.getLogger(TicketReservationExpiry.class);
    private final TicketRepository ticketRepository;
    private final TicketPurchaseSaga saga;

    TicketReservationExpiry(TicketRepository ticketRepository, TicketPurchaseSaga saga) {
        this.ticketRepository = ticketRepository;
        this.saga = saga;
    }

    @Scheduled(fixedDelayString = "${biletio.ticket.expiration-delay-ms:1000}")
    public void expire() {
        for (Long ticketId : ticketRepository.findExpiredTicketIds()) {
            try {
                saga.expire(ticketId);
            } catch (RuntimeException ex) {
                logger.error("Exception occurred.", ex);
            }
        }
    }
}
