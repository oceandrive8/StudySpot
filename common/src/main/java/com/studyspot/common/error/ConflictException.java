package com.studyspot.common.error;

import org.springframework.http.HttpStatus;

/** 409: the request conflicts with the current state (duplicate, concurrent update). */
public class ConflictException extends ApiException {

    public ConflictException(String detail) {
        super(HttpStatus.CONFLICT, "Conflict", detail);
    }
}
