package com.melih.biletio.ticket.notification;

import com.melih.biletio.observability.LogContext;
import com.melih.biletio.ticket.entity.Ticket;
import com.melih.biletio.ticket.entity.TicketState;
import com.melih.biletio.ticket.messaging.TicketPurchaseMessages.Confirmation;
import com.melih.biletio.ticket.messaging.TicketPurchaseMessages;
import com.melih.biletio.ticket.repository.TicketRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
@ConditionalOnProperty(name = "biletio.notification.enabled", havingValue = "true")
class TicketNotificationListener {

    private static final Logger logger = LoggerFactory.getLogger(TicketNotificationListener.class);

    private final LogContext logContext;
    private final ObjectMapper objectMapper;
    private final TicketRepository ticketRepository;
    private final JdbcClient jdbcClient;
    private final NotificationDetailsClient detailsClient;
    private final TicketMailFunctionClient functionClient;

    TicketNotificationListener(
            ObjectMapper objectMapper,
            TicketRepository ticketRepository,
            JdbcClient jdbcClient,
            NotificationDetailsClient detailsClient,
            TicketMailFunctionClient functionClient,
            LogContext logContext) {
        this.logContext = logContext;
        this.objectMapper = objectMapper;
        this.ticketRepository = ticketRepository;
        this.jdbcClient = jdbcClient;
        this.detailsClient = detailsClient;
        this.functionClient = functionClient;
    }

    @KafkaListener(
            topics = TicketPurchaseMessages.TICKET_CONFIRMED,
            groupId = "ticket-email",
            properties = "max.poll.records=1")
    @Transactional
    public void onConfirmed(String payload) {
        Confirmation confirmation;
        try {
            confirmation = objectMapper.readValue(payload, Confirmation.class);
        } catch (JacksonException ex) {
            logger.error("Exception occurred.", ex);
            return;
        }
        if (confirmation == null || confirmation.ticketId() < 1 || !"TICKET_CONFIRMED".equals(confirmation.type())) {
            logger.warn("Ignoring an invalid ticket confirmation notification.");
            return;
        }

        Ticket ticket = ticketRepository.findById(confirmation.ticketId()).orElseThrow();
        logContext.user(ticket.getBuyerId());
        logContext.ticket(ticket.getId().toString());
        if (ticket.getState() != TicketState.CONFIRMED) {
            logger.warn("Ignoring a notification for a ticket that is not confirmed.");
            return;
        }
        jdbcClient.sql("""
                INSERT INTO ticket_email_delivery (ticket_id) VALUES (:ticketId)
                ON CONFLICT (ticket_id) DO NOTHING
                """)
                .param("ticketId", ticket.getId())
                .update();
        boolean sent = jdbcClient.sql("""
                SELECT sent_at IS NOT NULL FROM ticket_email_delivery WHERE ticket_id = :ticketId FOR UPDATE
                """)
                .param("ticketId", ticket.getId())
                .query(Boolean.class)
                .single();
        if (sent) {
            return;
        }

        functionClient.send(detailsClient.getRequest(ticket));
        jdbcClient.sql("UPDATE ticket_email_delivery SET sent_at = CURRENT_TIMESTAMP WHERE ticket_id = :ticketId")
                .param("ticketId", ticket.getId())
                .update();
    }
}
