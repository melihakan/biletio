package com.melih.biletio.identity.webapi;

import com.melih.biletio.identity.service.AuthService;
import com.melih.biletio.identity.service.AuthService.LoginAnswer;
import com.melih.biletio.identity.service.AuthService.LoginRequest;
import com.melih.biletio.identity.service.AuthService.LoginStatus;
import com.melih.biletio.identity.service.AuthService.LogoutAnswer;
import com.melih.biletio.identity.service.AuthService.LogoutRequest;
import com.melih.biletio.identity.service.AuthService.SessionStatus;
import com.melih.biletio.identity.service.AuthService.RegisterAnswer;
import com.melih.biletio.identity.service.AuthService.RegisterRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
class AuthController {

    private final AuthService authService;

    AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping(path = "/login", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    LoginAnswer login(@Valid @RequestBody LoginRequest request, HttpServletResponse response) {
        LoginAnswer answer = authService.login(request);
        HttpStatus status = switch (answer.status()) {
            case SUCCESS -> HttpStatus.OK;
            case INVALID_REQUEST -> HttpStatus.BAD_REQUEST;
            case INVALID_CREDENTIALS -> HttpStatus.UNAUTHORIZED;
            case FAILURE -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
        response.setStatus(status.value());
        return answer;
    }

    @PostMapping("/register")
    RegisterAnswer register(@Valid @RequestBody RegisterRequest request, HttpServletResponse response) {
        RegisterAnswer answer = authService.register(request);
        response.setStatus(switch (answer.status()) {
            case SUCCESS -> 201;
            case INVALID_REQUEST -> 400;
            case CONFLICT -> 409;
            case FAILURE -> 500;
        });
        return answer;
    }

    @PostMapping("/logout")
    ResponseEntity<Void> logout(JwtAuthenticationToken authentication) {
        LogoutAnswer answer = authService.logout(new LogoutRequest(authentication.getToken()));
        if (answer.status() == SessionStatus.SUCCESS) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.internalServerError().build();
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    LoginAnswer invalidRequest() {
        return new LoginAnswer(LoginStatus.INVALID_REQUEST, null, null, null);
    }
}
