package com.melih.biletio.event.messaging;

import java.util.Optional;

import com.melih.biletio.event.entity.CampusEvent;
import com.melih.biletio.event.messaging.CapacityMessages.Command;
import com.melih.biletio.event.messaging.CapacityMessages.PurchaseResult;
import com.melih.biletio.event.repository.EventRepository;
import com.melih.biletio.observability.LogContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
class CapacityCommandListener {

    private static final Logger logger = LoggerFactory.getLogger(CapacityCommandListener.class);

    private final LogContext logContext;
    private final EventRepository eventRepository;
    private final JdbcClient jdbcClient;
    private final EventOutbox eventOutbox;
    private final ObjectMapper objectMapper;

    CapacityCommandListener(
            EventRepository eventRepository,
            JdbcClient jdbcClient,
            EventOutbox eventOutbox,
            ObjectMapper objectMapper,
            LogContext logContext) {
        this.logContext = logContext;
        this.eventRepository = eventRepository;
        this.jdbcClient = jdbcClient;
        this.eventOutbox = eventOutbox;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = CapacityMessages.CAPACITY_COMMANDS)
    @Transactional
    public void onCommand(String payload) {
        Command command;
        try {
            command = objectMapper.readValue(payload, Command.class);
        } catch (JacksonException ex) {
            logger.error("Exception occurred.", ex);
            return;
        }
        if (command == null || !command.isValid()) {
            logger.warn("Ignoring an invalid capacity command.");
            return;
        }

        logContext.user(command.buyerId());
        logContext.ticket(Long.toString(command.ticketId()));
        int claimed = jdbcClient.sql("""
                INSERT INTO capacity_command (command_id, ticket_id, event_id, buyer_id, command_type)
                VALUES (:commandId, :ticketId, :eventId, :buyerId, :type)
                ON CONFLICT (command_id) DO NOTHING
                """)
                .param("commandId", command.commandId())
                .param("ticketId", command.ticketId())
                .param("eventId", command.eventId())
                .param("buyerId", command.buyerId())
                .param("type", command.type())
                .update();

        if (claimed == 0) {
            replay(command);
            return;
        }

        CampusEvent event = eventRepository.lockEvent(command.eventId()).orElse(null);
        Optional<Reservation> reservation = jdbcClient.sql("""
                SELECT event_id, buyer_id, amount_minor, currency, released
                FROM capacity_reservation WHERE ticket_id = :ticketId
                """)
                .param("ticketId", command.ticketId())
                .query((row, index) -> new Reservation(
                        row.getLong("event_id"), row.getString("buyer_id"),
                        row.getLong("amount_minor"), row.getString("currency"), row.getBoolean("released")))
                .optional();

        PurchaseResult result;
        if ("RESERVE_CAPACITY".equals(command.type())) {
            result = reserve(command, event, reservation);
        } else {
            result = release(command, event, reservation);
        }

        jdbcClient.sql("""
                UPDATE capacity_command
                SET result_type = :type, amount_minor = :amount, currency = :currency
                WHERE command_id = :commandId
                """)
                .param("type", result.type())
                .param("amount", result.amountMinor(), java.sql.Types.BIGINT)
                .param("currency", result.currency(), java.sql.Types.VARCHAR)
                .param("commandId", command.commandId())
                .update();
        eventOutbox.enqueue(result);
    }

    private PurchaseResult reserve(Command command, CampusEvent event, Optional<Reservation> existing) {
        if (existing.isPresent()) {
            Reservation reservation = existing.get();
            if (reservation.eventId() == command.eventId() && reservation.buyerId().equals(command.buyerId())
                    && !reservation.released()) {
                return new PurchaseResult(
                        command.commandId(), "CAPACITY_RESERVED", command.ticketId(),
                        reservation.amountMinor(), reservation.currency());
            }
            return rejected(command);
        }

        if (event == null || !event.reserve()) {
            return rejected(command);
        }

        insertReservation(command, event, false);
        return new PurchaseResult(
                command.commandId(), "CAPACITY_RESERVED", command.ticketId(), event.getAmountMinor(), event.getCurrency());
    }

    private PurchaseResult release(Command command, CampusEvent event, Optional<Reservation> existing) {
        if (existing.isPresent()) {
            Reservation reservation = existing.get();
            if (reservation.eventId() != command.eventId() || !reservation.buyerId().equals(command.buyerId())) {
                throw new IllegalStateException("Capacity release does not match the ticket reservation.");
            }
            if (!reservation.released()) {
                if (event == null) {
                    throw new IllegalStateException("Reserved event was not found.");
                }
                event.release();
                jdbcClient.sql("UPDATE capacity_reservation SET released = TRUE WHERE ticket_id = :ticketId")
                        .param("ticketId", command.ticketId())
                        .update();
            }
        } else if (event != null) {
            // A release arriving first prevents a delayed reserve from allocating capacity.
            insertReservation(command, event, true);
        }
        return new PurchaseResult(command.commandId(), "CAPACITY_RELEASED", command.ticketId(), null, null);
    }

    private void insertReservation(Command command, CampusEvent event, boolean released) {
        jdbcClient.sql("""
                INSERT INTO capacity_reservation (ticket_id, event_id, buyer_id, amount_minor, currency, released)
                VALUES (:ticketId, :eventId, :buyerId, :amount, :currency, :released)
                """)
                .param("ticketId", command.ticketId())
                .param("eventId", command.eventId())
                .param("buyerId", command.buyerId())
                .param("amount", event.getAmountMinor())
                .param("currency", event.getCurrency())
                .param("released", released)
                .update();
    }

    private void replay(Command command) {
        Optional<PurchaseResult> previous = jdbcClient.sql("""
                SELECT result_type, amount_minor, currency FROM capacity_command
                WHERE command_id = :commandId AND ticket_id = :ticketId
                    AND event_id = :eventId AND buyer_id = :buyerId AND command_type = :type
                """)
                .param("commandId", command.commandId())
                .param("ticketId", command.ticketId())
                .param("eventId", command.eventId())
                .param("buyerId", command.buyerId())
                .param("type", command.type())
                .query((row, index) -> new PurchaseResult(
                        command.commandId(), row.getString("result_type"), command.ticketId(),
                        row.getObject("amount_minor", Long.class), row.getString("currency")))
                .optional();
        if (previous.isEmpty()) {
            logger.warn("Ignoring a reused capacity command ID with different request fields.");
            return;
        }
        eventOutbox.enqueue(previous.get());
    }

    private PurchaseResult rejected(Command command) {
        return new PurchaseResult(command.commandId(), "CAPACITY_REJECTED", command.ticketId(), null, null);
    }

    private record Reservation(long eventId, String buyerId, long amountMinor, String currency, boolean released) {
    }
}
