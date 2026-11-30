package com.melih.biletio.ticket.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.melih.biletio.ticket.entity.TicketFailureReason;
import com.melih.biletio.ticket.entity.TicketState;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public interface TicketService {

    CreateAnswer create(String buyerId, UUID requestKey, CreateRequest request);

    GetAnswer get(String buyerId, GetRequest request);

    SearchAnswer search(String buyerId, SearchRequest request);

    AdminSearchAnswer adminSearch(AdminSearchRequest request);

    record AdminSearchRequest(@Valid TicketFilter filter, @Valid PagingContext pagingContext) {
    }

    record TicketFilter(@Positive Long eventId, @Size(max = 255) String buyerId, TicketState state) {
    }

    record AdminTicketView(String buyerId, TicketView ticket) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record AdminSearchAnswer(
            Status status, List<AdminTicketView> tickets, Integer page, Integer size, Long totalElements) {
    }

    record CreateRequest(@NotNull @Positive Long eventId) {
    }

    record GetRequest(@NotNull @Positive Long ticketId) {
    }

    record SearchRequest(@Valid PagingContext pagingContext) {
    }

    record PagingContext(@NotNull @Min(0) @Max(10000) Integer page, @NotNull @Min(1) @Max(100) Integer size) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record CreateAnswer(Status status, TicketView ticket) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record GetAnswer(Status status, TicketView ticket) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record SearchAnswer(Status status, List<TicketView> tickets, Integer page, Integer size, Long totalElements) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record TicketView(
            long id,
            long eventId,
            TicketState state,
            Long amountMinor,
            String currency,
            TicketFailureReason failureReason,
            Instant createdAt,
            Instant updatedAt,
            Instant expiresAt) {
    }

    enum Status {
        ACCEPTED,
        SUCCESS,
        INVALID_REQUEST,
        NOT_FOUND,
        CONFLICT,
        FAILURE
    }
}
