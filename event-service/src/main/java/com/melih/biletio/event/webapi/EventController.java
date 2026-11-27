package com.melih.biletio.event.webapi;

import com.melih.biletio.event.service.EventService;
import com.melih.biletio.event.service.EventService.CreateAnswer;
import com.melih.biletio.event.service.EventService.CreateRequest;
import com.melih.biletio.event.service.EventService.GetAnswer;
import com.melih.biletio.event.service.EventService.GetRequest;
import com.melih.biletio.event.service.EventService.GetV2Answer;
import com.melih.biletio.event.service.EventService.SearchAnswer;
import com.melih.biletio.event.service.EventService.SearchRequest;
import com.melih.biletio.event.service.EventService.Status;
import com.melih.biletio.event.service.EventService.UpdateAnswer;
import com.melih.biletio.event.service.EventService.UpdateRequest;
import com.melih.biletio.event.service.EventService.DeleteAnswer;
import com.melih.biletio.event.service.EventService.DeleteRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api", produces = MediaType.APPLICATION_JSON_VALUE)
class EventController {

    private final EventService eventService;

    EventController(EventService eventService) {
        this.eventService = eventService;
    }

    @PostMapping("/v1/events/create")
    CreateAnswer create(@Valid @RequestBody CreateRequest request, HttpServletResponse response) {
        CreateAnswer answer = eventService.create(request);
        response.setStatus(answer.status() == Status.SUCCESS ? 201 : 500);
        return answer;
    }

    @PostMapping("/v1/events/get")
    GetAnswer get(@Valid @RequestBody GetRequest request, HttpServletResponse response) {
        GetAnswer answer = eventService.get(request);
        response.setStatus(switch (answer.status()) {
            case SUCCESS -> 200;
            case NOT_FOUND -> 404;
            default -> 500;
        });
        return answer;
    }

    @PostMapping("/v2/events/get")
    GetV2Answer getV2(@Valid @RequestBody GetRequest request, HttpServletResponse response) {
        GetV2Answer answer = eventService.getV2(request);
        response.setStatus(switch (answer.status()) {
            case SUCCESS -> 200;
            case NOT_FOUND -> 404;
            default -> 500;
        });
        return answer;
    }

    @PostMapping("/v1/events/search")
    SearchAnswer search(@Valid @RequestBody SearchRequest request, HttpServletResponse response) {
        SearchAnswer answer = eventService.search(request);
        response.setStatus(answer.status() == Status.SUCCESS ? 200 : 500);
        return answer;
    }

    @PostMapping("/v1/events/update")
    UpdateAnswer update(@Valid @RequestBody UpdateRequest request, HttpServletResponse response) {
        UpdateAnswer answer = eventService.update(request);
        response.setStatus(managementStatus(answer.status()));
        return answer;
    }

    @PostMapping("/v1/events/delete")
    DeleteAnswer delete(@Valid @RequestBody DeleteRequest request, HttpServletResponse response) {
        DeleteAnswer answer = eventService.delete(request);
        response.setStatus(managementStatus(answer.status()));
        return answer;
    }

    private int managementStatus(Status status) {
        return switch (status) {
            case SUCCESS -> 200;
            case NOT_FOUND -> 404;
            case CONFLICT -> 409;
            default -> 500;
        };
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    ErrorAnswer invalidRequest() {
        return new ErrorAnswer(Status.INVALID_REQUEST);
    }

    record ErrorAnswer(Status status) {
    }
}
