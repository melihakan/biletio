package com.melih.biletio.ticket.messaging;

import com.melih.biletio.ticket.messaging.TicketPurchaseMessages.PurchaseResult;
import com.melih.biletio.ticket.service.TicketPurchaseSaga;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
class TicketPurchaseListener {

    private static final Logger logger = LoggerFactory.getLogger(TicketPurchaseListener.class);

    private final TicketPurchaseSaga ticketPurchaseSaga;
    private final ObjectMapper objectMapper;

    TicketPurchaseListener(TicketPurchaseSaga ticketPurchaseSaga, ObjectMapper objectMapper) {
        this.ticketPurchaseSaga = ticketPurchaseSaga;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = TicketPurchaseMessages.PURCHASE_RESULTS)
    public void onPurchaseResult(String payload) {
        PurchaseResult result;
        try {
            result = objectMapper.readValue(payload, PurchaseResult.class);
        } catch (JacksonException ex) {
            logger.error("Exception occurred.", ex);
            return;
        }
        if (result == null || !result.isValid()) {
            logger.warn("Ignoring an invalid ticket purchase result.");
            return;
        }
        ticketPurchaseSaga.handle(result);
    }
}
