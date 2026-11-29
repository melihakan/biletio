package com.melih.biletio.identity.service;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.security.oauth2.jwt.Jwt;

public interface AuthService {

    LoginAnswer login(LoginRequest request);

    RegisterAnswer register(RegisterRequest request);

    LogoutAnswer logout(LogoutRequest request);

    GetSessionAnswer getSession(GetSessionRequest request);

    record LoginRequest(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(max = 72) String password) {

        @Override
        public String toString() {
            return "LoginRequest[redacted]";
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record LoginAnswer(LoginStatus status, String accessToken, String tokenType, Integer expiresIn) {
    }

    enum LoginStatus {
        SUCCESS,
        INVALID_REQUEST,
        INVALID_CREDENTIALS,
        FAILURE
    }

    record RegisterRequest(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(min = 6, max = 72) String password) {

        @Override
        public String toString() {
            return "RegisterRequest[redacted]";
        }
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record RegisterAnswer(RegisterStatus status, Long userId) {
    }

    enum RegisterStatus {
        SUCCESS,
        INVALID_REQUEST,
        CONFLICT,
        FAILURE
    }

    record LogoutRequest(Jwt token) {
    }

    record LogoutAnswer(SessionStatus status) {
    }

    record GetSessionRequest(Jwt token) {
    }

    record GetSessionAnswer(SessionStatus status) {
    }

    enum SessionStatus {
        SUCCESS,
        REVOKED,
        FAILURE
    }
}
