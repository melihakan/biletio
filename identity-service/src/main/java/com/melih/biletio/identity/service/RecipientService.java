package com.melih.biletio.identity.service;

import com.fasterxml.jackson.annotation.JsonInclude;

public interface RecipientService {

    GetAnswer get(GetRequest request);

    record GetRequest(long userId) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record GetAnswer(Status status, String email) {
    }

    enum Status {
        SUCCESS,
        NOT_FOUND,
        FAILURE
    }
}
