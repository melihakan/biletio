package com.melih.biletio.ticket.entity;

public enum TicketState {
    PENDING_RESERVATION,
    PENDING_PAYMENT,
    RELEASING_CAPACITY,
    CONFIRMED,
    FAILED
}
