package com.melih.biletio.ticket.repository;

import java.util.Optional;
import java.util.List;
import java.util.UUID;

import com.melih.biletio.ticket.entity.Ticket;
import com.melih.biletio.ticket.entity.TicketState;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TicketRepository extends JpaRepository<Ticket, Long> {

    @Modifying
    @Query(value = """
            INSERT INTO ticket (buyer_id, event_id, request_key, state, pending_command_id, created_at, updated_at)
            VALUES (:buyerId, :eventId, :requestKey, 'PENDING_RESERVATION', :commandId, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
            ON CONFLICT (buyer_id, request_key) DO NOTHING
            """, nativeQuery = true)
    int insertPendingTicket(
            @Param("buyerId") String buyerId,
            @Param("eventId") long eventId,
            @Param("requestKey") UUID requestKey,
            @Param("commandId") UUID commandId);

    @Query(value = """
            SELECT id FROM ticket
            WHERE state IN ('PENDING_RESERVATION', 'PENDING_PAYMENT') AND expires_at <= CURRENT_TIMESTAMP
            ORDER BY expires_at LIMIT 100
            """, nativeQuery = true)
    List<Long> findExpiredTicketIds();

    @Query("select t from Ticket t where t.buyerId = :buyerId and t.requestKey = :requestKey")
    Optional<Ticket> findRequestedTicket(@Param("buyerId") String buyerId, @Param("requestKey") UUID requestKey);

    @Query("select t from Ticket t where t.id = :ticketId and t.buyerId = :buyerId")
    Optional<Ticket> findOwnedTicket(@Param("ticketId") long ticketId, @Param("buyerId") String buyerId);

    @Query("select t from Ticket t where t.buyerId = :buyerId order by t.createdAt desc, t.id desc")
    Page<Ticket> findOwnedTickets(@Param("buyerId") String buyerId, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Ticket t where t.id = :ticketId")
    Optional<Ticket> lockTicket(@Param("ticketId") long ticketId);

    @Query("""
            select t from Ticket t
            where (:eventId is null or t.eventId = :eventId)
                and (:buyerId is null or t.buyerId = :buyerId)
                and (:state is null or t.state = :state)
            order by t.createdAt desc, t.id desc
            """)
    Page<Ticket> searchAllTickets(
            @Param("eventId") Long eventId,
            @Param("buyerId") String buyerId,
            @Param("state") TicketState state,
            Pageable pageable);
}
