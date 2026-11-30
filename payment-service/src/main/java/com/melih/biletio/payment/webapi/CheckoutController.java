package com.melih.biletio.payment.webapi;

import com.melih.biletio.payment.checkout.CheckoutService;
import com.melih.biletio.payment.checkout.CheckoutService.CheckoutAnswer;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/payments")
class CheckoutController {

    private static final Logger logger = LoggerFactory.getLogger(CheckoutController.class);
    private final CheckoutService checkoutService;

    CheckoutController(CheckoutService checkoutService) {
        this.checkoutService = checkoutService;
    }

    @PostMapping("/checkout")
    CheckoutAnswer checkout(JwtAuthenticationToken authentication, @Valid @RequestBody CheckoutRequest request) {
        return checkoutService.checkout(authentication.getToken().getSubject(), request.ticketId());
    }

    @PostMapping(value = "/callback", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            produces = MediaType.TEXT_HTML_VALUE)
    ResponseEntity<String> callback(@RequestParam String token) {
        if (token.isBlank() || token.length() > 512) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        long ticketId = checkoutService.ticketForToken(token)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST));
        checkoutService.reconcile(ticketId);
        return ResponseEntity.ok().header("Cache-Control", "no-store")
                .header("Content-Security-Policy", "default-src 'none'")
                .body("""
                        <!doctype html><html lang="tr"><meta charset="utf-8"><meta name="viewport" content="width=device-width">
                        <title>Biletio ödeme sonucu</title><h1>Ödeme sonucu kontrol ediliyor</h1>
                        <p>Bu sekmeyi kapatıp açık Biletio sekmesindeki bilet detayından sonucu takip edebilirsiniz.</p></html>
                        """);
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class})
    ResponseEntity<ErrorAnswer> invalidRequest() {
        return ResponseEntity.badRequest().body(new ErrorAnswer("INVALID_REQUEST"));
    }

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<ErrorAnswer> businessError(ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode()).body(new ErrorAnswer(switch (ex.getStatusCode().value()) {
            case 400 -> "INVALID_REQUEST";
            case 404 -> "NOT_FOUND";
            case 409 -> "CONFLICT";
            default -> "FAILURE";
        }));
    }

    @ExceptionHandler(RuntimeException.class)
    ResponseEntity<ErrorAnswer> unavailable(RuntimeException ex) {
        logger.error("Exception occurred.", ex);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(new ErrorAnswer("PAYMENT_UNAVAILABLE"));
    }

    record CheckoutRequest(@NotNull @Positive Long ticketId) {
    }

    record ErrorAnswer(String status) {
    }
}
