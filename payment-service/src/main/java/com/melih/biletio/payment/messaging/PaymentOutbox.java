package com.melih.biletio.payment.messaging;

import java.util.Optional;
import java.util.concurrent.ExecutionException;

import com.melih.biletio.observability.CorrelationKafka;
import com.melih.biletio.observability.LogContext;
import com.melih.biletio.payment.messaging.PaymentMessages.PurchaseResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Component
public class PaymentOutbox {

    private static final Logger logger = LoggerFactory.getLogger(PaymentOutbox.class);

    private final CorrelationKafka correlationKafka;
    private final LogContext logContext;
    private final JdbcClient jdbcClient;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public PaymentOutbox(
            JdbcClient jdbcClient,
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            LogContext logContext,
            CorrelationKafka correlationKafka) {
        this.correlationKafka = correlationKafka;
        this.logContext = logContext;
        this.jdbcClient = jdbcClient;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueue(PurchaseResult result) {
        jdbcClient.sql("""
                INSERT INTO payment_outbox (ticket_id, topic, payload, correlation_id, user_id)
                VALUES (:ticketId, :topic, :payload, :correlationId, :userId)
                """)
                .param("ticketId", result.ticketId())
                .param("correlationId", logContext.correlationId())
                .param("userId", logContext.userId(), java.sql.Types.VARCHAR)
                .param("topic", PaymentMessages.PURCHASE_RESULTS)
                .param("payload", objectMapper.writeValueAsString(result))
                .update();
    }

    @Scheduled(fixedDelayString = "${biletio.payment.outbox-delay-ms:250}")
    @Transactional(rollbackFor = Exception.class)
    public void publish() throws InterruptedException, ExecutionException {
        Optional<OutboxMessage> next = jdbcClient.sql("""
                SELECT id, ticket_id, topic, payload, correlation_id, user_id
                FROM payment_outbox
                ORDER BY id
                LIMIT 1
                FOR UPDATE SKIP LOCKED
                """)
                .query((row, index) -> new OutboxMessage(
                        row.getLong("id"),
                        row.getLong("ticket_id"),
                        row.getString("topic"),
                        row.getString("payload"), row.getString("correlation_id"), row.getString("user_id")))
                .optional();
        if (next.isEmpty()) {
            return;
        }

        OutboxMessage message = next.get();
        try (LogContext.Scope context = logContext.open(
                message.correlationId(), message.userId(), Long.toString(message.ticketId()))) {
            try {
                kafkaTemplate.send(correlationKafka.record(
                        message.topic(), message.ticketId(), message.payload(), message.correlationId(), message.userId())).get();
                jdbcClient.sql("DELETE FROM payment_outbox WHERE id = :id").param("id", message.id()).update();
                logger.info("Outbox record published topic={}", message.topic());
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                logger.error("Exception occurred.", ex);
                throw ex;
            } catch (ExecutionException | RuntimeException ex) {
                logger.error("Exception occurred.", ex);
                throw ex;
            }
        }
    }

    private record OutboxMessage(
            long id, long ticketId, String topic, String payload, String correlationId, String userId) {
    }
}
