package com.melih.biletio.identity.webapi;

import com.melih.biletio.identity.service.RecipientService;
import com.melih.biletio.identity.service.RecipientService.GetAnswer;
import com.melih.biletio.identity.service.RecipientService.GetRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/notifications/users")
class RecipientController {

    private final RecipientService recipientService;

    RecipientController(RecipientService recipientService) {
        this.recipientService = recipientService;
    }

    @GetMapping("/{userId}")
    GetAnswer get(@PathVariable long userId, HttpServletResponse response) {
        GetAnswer answer = recipientService.get(new GetRequest(userId));
        response.setStatus(switch (answer.status()) {
            case SUCCESS -> 200;
            case NOT_FOUND -> 404;
            case FAILURE -> 500;
        });
        return answer;
    }
}
