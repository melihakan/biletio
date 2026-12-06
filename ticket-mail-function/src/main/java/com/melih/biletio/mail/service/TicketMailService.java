package com.melih.biletio.mail.service;

import java.time.Instant;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public interface TicketMailService {

    SendAnswer send(SendRequest request);

    record SendRequest(
            @Positive long ticketId,
            @NotBlank @Email @Size(max = 254) String recipient,
            @NotBlank @Size(max = 200) String eventTitle,
            @NotBlank @Size(max = 250) String location,
            @NotNull Instant startsAt,
            @PositiveOrZero long amountMinor,
            @NotNull @Pattern(regexp = "[A-Z]{3}") String currency,
            String correlationId,
            String userId) {
    }

    record SendAnswer(String status, long ticketId) {
    }
}
