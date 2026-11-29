package com.melih.biletio.ticket.webapi;

import java.util.UUID;

import com.melih.biletio.ticket.service.TicketService;
import com.melih.biletio.ticket.service.TicketService.CreateAnswer;
import com.melih.biletio.ticket.service.TicketService.CreateRequest;
import com.melih.biletio.ticket.service.TicketService.GetAnswer;
import com.melih.biletio.ticket.service.TicketService.GetRequest;
import com.melih.biletio.ticket.service.TicketService.SearchAnswer;
import com.melih.biletio.ticket.service.TicketService.SearchRequest;
import com.melih.biletio.ticket.service.TicketService.Status;
import com.melih.biletio.ticket.service.TicketService.AdminSearchAnswer;
import com.melih.biletio.ticket.service.TicketService.AdminSearchRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestController
@RequestMapping(path = "/api/v1/tickets", produces = MediaType.APPLICATION_JSON_VALUE)
class TicketController {

    private final TicketService ticketService;

    TicketController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    @PostMapping("/create")
    CreateAnswer create(
            JwtAuthenticationToken authentication,
            @RequestHeader("Idempotency-Key") UUID requestKey,
            @Valid @RequestBody CreateRequest request,
            HttpServletResponse response) {
        CreateAnswer answer = ticketService.create(authentication.getToken().getSubject(), requestKey, request);
        response.setStatus(httpStatus(answer.status()).value());
        return answer;
    }

    @PostMapping("/get")
    GetAnswer get(
            JwtAuthenticationToken authentication,
            @Valid @RequestBody GetRequest request,
            HttpServletResponse response) {
        GetAnswer answer = ticketService.get(authentication.getToken().getSubject(), request);
        response.setStatus(httpStatus(answer.status()).value());
        return answer;
    }

    @PostMapping("/search")
    SearchAnswer search(
            JwtAuthenticationToken authentication,
            @Valid @RequestBody SearchRequest request,
            HttpServletResponse response) {
        SearchAnswer answer = ticketService.search(authentication.getToken().getSubject(), request);
        response.setStatus(httpStatus(answer.status()).value());
        return answer;
    }

    @PostMapping("/admin/search")
    AdminSearchAnswer adminSearch(@Valid @RequestBody AdminSearchRequest request, HttpServletResponse response) {
        AdminSearchAnswer answer = ticketService.adminSearch(request);
        response.setStatus(httpStatus(answer.status()).value());
        return answer;
    }

    @ExceptionHandler({
            MethodArgumentNotValidException.class,
            HttpMessageNotReadableException.class,
            MissingRequestHeaderException.class,
            MethodArgumentTypeMismatchException.class
    })
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    ErrorAnswer invalidRequest() {
        return new ErrorAnswer(Status.INVALID_REQUEST);
    }

    private HttpStatus httpStatus(Status status) {
        return switch (status) {
            case ACCEPTED -> HttpStatus.ACCEPTED;
            case SUCCESS -> HttpStatus.OK;
            case INVALID_REQUEST -> HttpStatus.BAD_REQUEST;
            case NOT_FOUND -> HttpStatus.NOT_FOUND;
            case CONFLICT -> HttpStatus.CONFLICT;
            case FAILURE -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
    }

    record ErrorAnswer(Status status) {
    }
}
