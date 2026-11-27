package com.melih.biletio.event.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "campus_event")
public class CampusEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false)
    private Long id;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "location", nullable = false, length = 250)
    private String location;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "capacity", nullable = false)
    private int capacity;

    @Column(name = "reserved_count", nullable = false)
    private int reservedCount;

    @Column(name = "amount_minor", nullable = false)
    private long amountMinor;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    public CampusEvent() {
    }

    public CampusEvent setTitle(String title) {
        this.title = title;
        return this;
    }

    public CampusEvent setLocation(String location) {
        this.location = location;
        return this;
    }

    public CampusEvent setStartsAt(Instant startsAt) {
        this.startsAt = startsAt;
        return this;
    }

    public CampusEvent setCapacity(int capacity) {
        this.capacity = capacity;
        return this;
    }

    public CampusEvent setAmountMinor(long amountMinor) {
        this.amountMinor = amountMinor;
        return this;
    }

    public CampusEvent setCurrency(String currency) {
        this.currency = currency;
        return this;
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getLocation() {
        return location;
    }

    public Instant getStartsAt() {
        return startsAt;
    }

    public int getCapacity() {
        return capacity;
    }

    public int getReservedCount() {
        return reservedCount;
    }

    public long getAmountMinor() {
        return amountMinor;
    }

    public String getCurrency() {
        return currency;
    }


    public boolean reserve() {
        if (reservedCount >= capacity || !startsAt.isAfter(Instant.now())) {
            return false;
        }
        reservedCount++;
        return true;
    }

    public void release() {
        if (reservedCount < 1) {
            throw new IllegalStateException("Reserved capacity is inconsistent.");
        }
        reservedCount--;
    }
}
