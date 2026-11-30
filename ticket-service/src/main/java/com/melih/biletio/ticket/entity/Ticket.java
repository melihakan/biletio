package com.melih.biletio.ticket.entity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "ticket")
public class Ticket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @Column(name = "buyer_id", nullable = false, length = 255)
    private String buyerId;

    @Column(name = "event_id", nullable = false)
    private Long eventId;

    @Column(name = "request_key", nullable = false)
    private UUID requestKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "state", nullable = false, length = 24)
    private TicketState state;

    @Column(name = "pending_command_id")
    private UUID pendingCommandId;

    @Column(name = "amount_minor")
    private Long amountMinor;

    @Column(name = "currency", length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "failure_reason", length = 24)
    private TicketFailureReason failureReason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "release_reason", length = 24)
    private TicketFailureReason releaseReason;

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public TicketFailureReason getReleaseReason() {
        return releaseReason == null ? TicketFailureReason.PAYMENT_FAILED : releaseReason;
    }

    public boolean hasExpired() {
        return expiresAt != null && !Instant.now().isBefore(expiresAt);
    }

    protected Ticket() {
    }

    public Long getId() {
        return id;
    }

    public String getBuyerId() {
        return buyerId;
    }

    public Long getEventId() {
        return eventId;
    }

    public TicketState getState() {
        return state;
    }

    public UUID getPendingCommandId() {
        return pendingCommandId;
    }

    public Long getAmountMinor() {
        return amountMinor;
    }

    public String getCurrency() {
        return currency;
    }

    public TicketFailureReason getFailureReason() {
        return failureReason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void awaitPayment(UUID commandId, long amount, String currency, Instant expiresAt) {
        this.expiresAt = expiresAt;
        this.amountMinor = amount;
        this.currency = currency;
        transitionTo(TicketState.PENDING_PAYMENT, commandId, null);
    }

    public void awaitCapacityRelease(UUID commandId, TicketFailureReason reason) {
        this.releaseReason = reason;
        transitionTo(TicketState.RELEASING_CAPACITY, commandId, null);
    }

    public void confirm() {
        transitionTo(TicketState.CONFIRMED, null, null);
    }

    public void fail(TicketFailureReason reason) {
        transitionTo(TicketState.FAILED, null, reason);
    }

    private void transitionTo(TicketState state, UUID commandId, TicketFailureReason reason) {
        this.state = state;
        this.pendingCommandId = commandId;
        this.failureReason = reason;
        this.updatedAt = Instant.now();
    }
}
