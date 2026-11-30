package com.melih.biletio.payment.checkout;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.melih.biletio.observability.LogContext;
import com.melih.biletio.payment.messaging.PaymentMessages.Command;
import com.melih.biletio.payment.messaging.PaymentMessages.PurchaseResult;
import com.melih.biletio.payment.messaging.PaymentOutbox;
import com.melih.biletio.payment.repository.PaymentRepository;
import com.melih.biletio.payment.service.PaymentService.SimulationOutcome;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;

@Service
public class CheckoutService {

    private static final RowMapper<Session> SESSION_MAPPER = (row, index) -> new Session(
            row.getLong("ticket_id"), row.getObject("command_id", UUID.class), row.getLong("event_id"),
            row.getString("buyer_id"), row.getLong("amount_minor"), row.getString("currency"),
            row.getObject("expires_at", OffsetDateTime.class).toInstant(), row.getString("token"),
            row.getString("checkout_url"), row.getString("payment_id"), row.getString("result_type"),
            row.getBoolean("cancel_requested"), row.getBoolean("provider_finished"));
    private final JdbcClient jdbcClient;
    private final IyzicoClient iyzico;
    private final PaymentRepository paymentRepository;
    private final PaymentOutbox paymentOutbox;
    private final LogContext logContext;

    CheckoutService(JdbcClient jdbcClient, IyzicoClient iyzico, PaymentRepository paymentRepository,
                    PaymentOutbox paymentOutbox, LogContext logContext) {
        this.jdbcClient = jdbcClient;
        this.iyzico = iyzico;
        this.paymentRepository = paymentRepository;
        this.paymentOutbox = paymentOutbox;
        this.logContext = logContext;
    }

    @Transactional
    public void register(Command command) {
        Optional<String> previous = paymentRepository.getPreviousResult(command);
        if (previous.isPresent()) {
            paymentOutbox.enqueue(new PurchaseResult(command.commandId(), previous.get(), command.ticketId(),
                    command.amountMinor(), command.currency()));
            return;
        }
        jdbcClient.sql("""
                INSERT INTO payment_checkout (ticket_id, command_id, event_id, buyer_id, amount_minor, currency, expires_at)
                VALUES (:ticketId, :commandId, :eventId, :buyerId, :amount, :currency, :expiresAt)
                ON CONFLICT (ticket_id) DO NOTHING
                """)
                .param("ticketId", command.ticketId()).param("commandId", command.commandId())
                .param("eventId", command.eventId()).param("buyerId", command.buyerId())
                .param("amount", command.amountMinor()).param("currency", command.currency())
                .param("expiresAt", java.sql.Timestamp.from(command.expiresAt() == null
                        ? Instant.now().plusSeconds(300) : command.expiresAt())).update();
        Session session = lock(command.ticketId()).orElseThrow();
        if (!session.commandId().equals(command.commandId()) || session.eventId() != command.eventId()
                || !session.buyerId().equals(command.buyerId()) || session.amountMinor() != command.amountMinor()
                || !session.currency().equals(command.currency())) {
            throw new IllegalArgumentException("Payment command conflicts with the recorded reservation.");
        }
        if (session.amountMinor() == 0 && !expired(session) && !cancelled(session)) {
            finish(session, true);
            markFinished(session.ticketId());
        }
    }

    @Transactional
    public void cancel(Command command) {
        jdbcClient.sql("""
                INSERT INTO payment_cancellation (ticket_id, event_id, buyer_id)
                VALUES (:ticketId, :eventId, :buyerId) ON CONFLICT (ticket_id) DO NOTHING
                """).param("ticketId", command.ticketId()).param("eventId", command.eventId())
                .param("buyerId", command.buyerId()).update();
        lock(command.ticketId()).ifPresent(session -> {
            if (session.eventId() != command.eventId() || !session.buyerId().equals(command.buyerId())) {
                throw new IllegalArgumentException("Payment cancellation does not match the reservation.");
            }
            jdbcClient.sql("""
                    UPDATE payment_checkout SET cancel_requested = TRUE, provider_finished = FALSE,
                        next_check_at = CURRENT_TIMESTAMP WHERE ticket_id = :ticketId AND cancelled = FALSE
                    """).param("ticketId", session.ticketId()).update();
        });
    }

    @Transactional
    public CheckoutAnswer checkout(String buyerId, long ticketId) {
        Session session = lock(ticketId).filter(value -> value.buyerId().equals(buyerId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (expired(session) || cancelled(session) || session.resultType() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
        if (session.token() != null) {
            return new CheckoutAnswer("SUCCESS", session.url(), session.expiresAt());
        }
        IyzicoClient.Checkout checkout = iyzico.initialize(ticketId, buyerId, session.commandId().toString(),
                session.amountMinor(), session.currency());
        if (expired(session)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
        jdbcClient.sql("""
                UPDATE payment_checkout SET token = :token, checkout_url = :url, provider_expires_at = :providerExpiresAt,
                    next_check_at = CURRENT_TIMESTAMP WHERE ticket_id = :ticketId
                """).param("token", checkout.token()).param("url", checkout.url())
                .param("providerExpiresAt", java.sql.Timestamp.from(Instant.now().plusSeconds(checkout.validitySeconds())))
                .param("ticketId", ticketId).update();
        return new CheckoutAnswer("SUCCESS", checkout.url(), session.expiresAt());
    }

    public List<Long> dueSessions() {
        return jdbcClient.sql("""
                SELECT ticket_id FROM payment_checkout
                WHERE token IS NOT NULL AND provider_finished = FALSE AND next_check_at <= CURRENT_TIMESTAMP
                ORDER BY next_check_at LIMIT 25
                """).query(Long.class).list();
    }

    public Optional<Long> ticketForToken(String token) {
        return jdbcClient.sql("SELECT ticket_id FROM payment_checkout WHERE token = :token")
                .param("token", token).query(Long.class).optional();
    }

    @Transactional
    public void reconcile(long ticketId) {
        Optional<Session> found = jdbcClient.sql("SELECT * FROM payment_checkout WHERE ticket_id = :ticketId FOR UPDATE SKIP LOCKED")
                .param("ticketId", ticketId).query(SESSION_MAPPER).optional();
        if (found.isEmpty() || found.get().token() == null || found.get().providerFinished()) {
            return;
        }
        Session session = found.get();
        logContext.user(session.buyerId());
        logContext.ticket(Long.toString(ticketId));
        boolean cancel = expired(session) || cancelled(session) || "PAYMENT_FAILED".equals(session.resultType());
        JsonNode result = iyzico.retrieve(session.token(), session.commandId().toString());
        String paymentStatus = result.path("paymentStatus").asText("");
        if ("success".equals(result.path("status").asText()) && "SUCCESS".equals(paymentStatus)) {
            iyzico.validatePayment(result, ticketId, session.amountMinor(), session.currency());
            String paymentId = result.path("paymentId").asText();
            jdbcClient.sql("UPDATE payment_checkout SET payment_id = :paymentId WHERE ticket_id = :ticketId")
                    .param("paymentId", paymentId).param("ticketId", ticketId).update();
            if (cancel || expired(session)) {
                iyzico.cancel(paymentId, "cancel-" + session.commandId());
                jdbcClient.sql("UPDATE payment_checkout SET cancelled = TRUE WHERE ticket_id = :ticketId")
                        .param("ticketId", ticketId).update();
                finish(session, false);
            } else {
                finish(session, true);
            }
            markFinished(ticketId);
        } else if ("success".equals(result.path("status").asText()) && "FAILURE".equals(paymentStatus)) {
            finish(session, false);
            markFinished(ticketId);
        } else {
            if (cancel) {
                finish(session, false);
            }
            jdbcClient.sql("""
                    UPDATE payment_checkout SET next_check_at = CURRENT_TIMESTAMP +
                        CASE WHEN provider_expires_at < CURRENT_TIMESTAMP THEN INTERVAL '60 seconds'
                        ELSE INTERVAL '10 seconds' END
                    WHERE ticket_id = :ticketId
                    """).param("ticketId", ticketId).update();
        }
    }

    private Optional<Session> lock(long ticketId) {
        return jdbcClient.sql("SELECT * FROM payment_checkout WHERE ticket_id = :ticketId FOR UPDATE")
                .param("ticketId", ticketId).query(SESSION_MAPPER).optional();
    }

    private boolean expired(Session session) {
        return !Instant.now().isBefore(session.expiresAt());
    }

    private boolean cancelled(Session session) {
        return session.cancelRequested() || jdbcClient.sql("SELECT EXISTS(SELECT 1 FROM payment_cancellation WHERE ticket_id = :ticketId)")
                .param("ticketId", session.ticketId()).query(Boolean.class).single();
    }

    private void finish(Session session, boolean success) {
        if (session.resultType() != null) {
            return;
        }
        String resultType = success ? "PAYMENT_SUCCEEDED" : "PAYMENT_FAILED";
        Command command = new Command(session.commandId(), "CHARGE_PAYMENT", session.ticketId(), session.eventId(),
                session.buyerId(), session.amountMinor(), session.currency(), session.expiresAt());
        paymentRepository.claimCommand(command);
        paymentRepository.insertPayment(command, success ? SimulationOutcome.SUCCEEDED : SimulationOutcome.DECLINED);
        paymentRepository.completeCommand(command, resultType);
        paymentOutbox.enqueue(new PurchaseResult(session.commandId(), resultType, session.ticketId(), session.amountMinor(), session.currency()));
        jdbcClient.sql("UPDATE payment_checkout SET result_type = :resultType WHERE ticket_id = :ticketId")
                .param("resultType", resultType).param("ticketId", session.ticketId()).update();
    }

    private void markFinished(long ticketId) {
        jdbcClient.sql("UPDATE payment_checkout SET provider_finished = TRUE WHERE ticket_id = :ticketId")
                .param("ticketId", ticketId).update();
    }

    public record CheckoutAnswer(String status, String checkoutUrl, Instant expiresAt) {
    }

    private record Session(long ticketId, UUID commandId, long eventId, String buyerId, long amountMinor,
                           String currency, Instant expiresAt, String token, String url, String paymentId,
                           String resultType, boolean cancelRequested, boolean providerFinished) {
    }
}
