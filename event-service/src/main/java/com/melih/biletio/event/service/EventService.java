package com.melih.biletio.event.service;

import java.time.Instant;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public interface EventService {

    CreateAnswer create(CreateRequest request);
    GetAnswer get(GetRequest request);
    GetV2Answer getV2(GetRequest request);
    SearchAnswer search(SearchRequest request);
    UpdateAnswer update(UpdateRequest request);
    DeleteAnswer delete(DeleteRequest request);

    record CreateRequest(
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 250) String location,
            @NotNull @Future Instant startsAt,
            @NotNull @Positive Integer capacity,
            @NotNull @PositiveOrZero Long amountMinor,
            @NotNull @Pattern(regexp = "[A-Z]{3}") String currency) {
    }

    record GetRequest(@NotNull @Positive Long eventId) {
    }

    record UpdateRequest(@NotNull @Positive Long eventId, @NotNull @Valid CreateRequest event) {
    }

    record DeleteRequest(@NotNull @Positive Long eventId) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record UpdateAnswer(Status status, EventView event) {
    }

    record DeleteAnswer(Status status) {
    }

    record SearchRequest(@Valid PagingContext pagingContext) {
    }

    record PagingContext(@NotNull @Min(0) @Max(10000) Integer page, @NotNull @Min(1) @Max(100) Integer size) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record CreateAnswer(Status status, EventView event) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record GetAnswer(Status status, EventView event) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record GetV2Answer(Status status, EventV2View event) {
    }

    record EventV2View(
            long id, String title, String location, Instant startsAt,
            int capacity, int availableCapacity, Price price) {
    }

    record Price(long amountMinor, String currency) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record SearchAnswer(Status status, List<EventView> events, Integer page, Integer size, Long totalElements) {
    }

    record EventView(
            long id, String title, String location, Instant startsAt,
            int capacity, int availableCapacity, long amountMinor, String currency) {
    }

    enum Status {
        SUCCESS,
        INVALID_REQUEST,
        NOT_FOUND,
        CONFLICT,
        FAILURE
    }
}
