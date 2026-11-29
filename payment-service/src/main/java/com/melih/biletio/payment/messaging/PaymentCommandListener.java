package com.melih.biletio.payment.messaging;

import com.melih.biletio.payment.messaging.PaymentMessages.Command;
import com.melih.biletio.payment.service.PaymentService;
import com.melih.biletio.payment.service.PaymentService.ProcessAnswer;
import com.melih.biletio.payment.service.PaymentService.ProcessRequest;
import com.melih.biletio.payment.service.PaymentService.Status;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
class PaymentCommandListener {

    private static final Logger logger = LoggerFactory.getLogger(PaymentCommandListener.class);

    private final PaymentService paymentService;
    private final ObjectMapper objectMapper;

    PaymentCommandListener(PaymentService paymentService, ObjectMapper objectMapper) {
        this.paymentService = paymentService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = PaymentMessages.PAYMENT_COMMANDS)
    public void onCommand(String payload) {
        Command command;
        try {
            command = objectMapper.readValue(payload, Command.class);
        } catch (JacksonException ex) {
            logger.error("Exception occurred.", ex);
            return;
        }

        ProcessAnswer answer = paymentService.process(new ProcessRequest(command));
        if (answer == null || answer.status() == Status.FAILURE) {
            // Infrastructure failures are retried without reporting a payment rejection.
            throw new IllegalStateException("Payment command could not be persisted.");
        }
        if (answer.status() == Status.INVALID_REQUEST) {
            logger.warn("Ignoring an invalid payment command.");
        }
    }
}
