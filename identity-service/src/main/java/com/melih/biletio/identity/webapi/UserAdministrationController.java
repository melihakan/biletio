package com.melih.biletio.identity.webapi;

import com.melih.biletio.identity.service.UserAdministrationService;
import com.melih.biletio.identity.service.UserAdministrationService.GetAnswer;
import com.melih.biletio.identity.service.UserAdministrationService.GetRequest;
import com.melih.biletio.identity.service.UserAdministrationService.SearchAnswer;
import com.melih.biletio.identity.service.UserAdministrationService.SearchRequest;
import com.melih.biletio.identity.service.UserAdministrationService.Status;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
class UserAdministrationController {

    private final UserAdministrationService userAdministrationService;

    UserAdministrationController(UserAdministrationService userAdministrationService) {
        this.userAdministrationService = userAdministrationService;
    }

    @PostMapping("/get")
    GetAnswer get(@Valid @RequestBody GetRequest request, HttpServletResponse response) {
        GetAnswer answer = userAdministrationService.get(request);
        response.setStatus(switch (answer.status()) {
            case SUCCESS -> 200;
            case NOT_FOUND -> 404;
            default -> 500;
        });
        return answer;
    }

    @PostMapping("/search")
    SearchAnswer search(@Valid @RequestBody SearchRequest request, HttpServletResponse response) {
        SearchAnswer answer = userAdministrationService.search(request);
        response.setStatus(answer.status() == Status.SUCCESS ? 200 : 500);
        return answer;
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    ErrorAnswer invalidRequest() {
        return new ErrorAnswer(Status.INVALID_REQUEST);
    }

    record ErrorAnswer(Status status) {
    }
}
