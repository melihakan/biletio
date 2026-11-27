package com.melih.biletio.event.webapi;

import com.melih.biletio.event.service.EventService;
import com.melih.biletio.event.service.EventService.GetAnswer;
import com.melih.biletio.event.service.EventService.GetRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/notifications/events")
class NotificationEventController {

    private final EventService eventService;

    NotificationEventController(EventService eventService) {
        this.eventService = eventService;
    }

    @GetMapping("/{eventId}")
    GetAnswer get(@PathVariable long eventId, HttpServletResponse response) {
        GetAnswer answer = eventService.get(new GetRequest(eventId));
        response.setStatus(switch (answer.status()) {
            case SUCCESS -> 200;
            case NOT_FOUND -> 404;
            default -> 500;
        });
        return answer;
    }
}
