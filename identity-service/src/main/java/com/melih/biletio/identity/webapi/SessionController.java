package com.melih.biletio.identity.webapi;

import com.melih.biletio.identity.service.AuthService;
import com.melih.biletio.identity.service.AuthService.GetSessionAnswer;
import com.melih.biletio.identity.service.AuthService.GetSessionRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/auth")
class SessionController {

    private final AuthService authService;

    SessionController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/session")
    ResponseEntity<Void> getSession(JwtAuthenticationToken authentication) {
        GetSessionAnswer answer = authService.getSession(new GetSessionRequest(authentication.getToken()));
        HttpStatus status = switch (answer.status()) {
            case SUCCESS -> HttpStatus.NO_CONTENT;
            case REVOKED -> HttpStatus.UNAUTHORIZED;
            case FAILURE -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
        return ResponseEntity.status(status).build();
    }
}
