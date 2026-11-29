package com.melih.biletio.payment.repository;

import java.util.Optional;

import com.melih.biletio.payment.messaging.PaymentMessages.Command;
import com.melih.biletio.payment.service.PaymentService.SimulationOutcome;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class PaymentRepository {

    private final JdbcClient jdbcClient;

    public PaymentRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public boolean claimCommand(Command command) {
        return jdbcClient.sql("""
                INSERT INTO payment_command (command_id, ticket_id, event_id, buyer_id, amount_minor, currency)
                VALUES (:commandId, :ticketId, :eventId, :buyerId, :amountMinor, :currency)
                ON CONFLICT (command_id) DO NOTHING
                """)
                .param("commandId", command.commandId())
                .param("ticketId", command.ticketId())
                .param("eventId", command.eventId())
                .param("buyerId", command.buyerId())
                .param("amountMinor", command.amountMinor())
                .param("currency", command.currency())
                .update() == 1;
    }

    public Optional<String> getPreviousResult(Command command) {
        return jdbcClient.sql("""
                SELECT result_type FROM payment_command
                WHERE command_id = :commandId AND ticket_id = :ticketId AND event_id = :eventId
                    AND buyer_id = :buyerId AND amount_minor = :amountMinor AND currency = :currency
                """)
                .param("commandId", command.commandId())
                .param("ticketId", command.ticketId())
                .param("eventId", command.eventId())
                .param("buyerId", command.buyerId())
                .param("amountMinor", command.amountMinor())
                .param("currency", command.currency())
                .query(String.class)
                .optional();
    }

    public void insertPayment(Command command, SimulationOutcome outcome) {
        jdbcClient.sql("""
                INSERT INTO payment (ticket_id, event_id, buyer_id, amount_minor, currency, outcome)
                VALUES (:ticketId, :eventId, :buyerId, :amountMinor, :currency, :outcome)
                ON CONFLICT (ticket_id) DO NOTHING
                """)
                .param("ticketId", command.ticketId())
                .param("eventId", command.eventId())
                .param("buyerId", command.buyerId())
                .param("amountMinor", command.amountMinor())
                .param("currency", command.currency())
                .param("outcome", outcome.name())
                .update();
    }

    public Optional<String> getPaymentOutcome(Command command) {
        return jdbcClient.sql("""
                SELECT outcome FROM payment
                WHERE ticket_id = :ticketId AND event_id = :eventId AND buyer_id = :buyerId
                    AND amount_minor = :amountMinor AND currency = :currency
                """)
                .param("ticketId", command.ticketId())
                .param("eventId", command.eventId())
                .param("buyerId", command.buyerId())
                .param("amountMinor", command.amountMinor())
                .param("currency", command.currency())
                .query(String.class)
                .optional();
    }

    public void completeCommand(Command command, String resultType) {
        jdbcClient.sql("UPDATE payment_command SET result_type = :resultType WHERE command_id = :commandId")
                .param("resultType", resultType)
                .param("commandId", command.commandId())
                .update();
    }
}
