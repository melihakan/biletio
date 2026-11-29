package com.melih.biletio.identity.service;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.melih.biletio.identity.entity.AccountRole;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public interface UserAdministrationService {

    GetAnswer get(GetRequest request);
    SearchAnswer search(SearchRequest request);

    record GetRequest(@NotNull @Positive Long userId) {
    }

    record SearchRequest(@Valid UserFilter filter, @Valid PagingContext pagingContext) {
    }

    record UserFilter(@Size(max = 254) String email, AccountRole role) {
    }

    record PagingContext(@NotNull @Min(0) @Max(10000) Integer page, @NotNull @Min(1) @Max(100) Integer size) {
    }

    record UserView(long id, String email, AccountRole role) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record GetAnswer(Status status, UserView user) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record SearchAnswer(Status status, List<UserView> users, Integer page, Integer size, Long totalElements) {
    }

    enum Status {
        SUCCESS,
        INVALID_REQUEST,
        NOT_FOUND,
        FAILURE
    }
}
