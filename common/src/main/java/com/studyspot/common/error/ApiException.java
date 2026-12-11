package com.studyspot.common.error;

import org.springframework.http.HttpStatus;

/**
 * Base class for expected errors. The shared handler turns any subclass into an
 * RFC 7807 ProblemDetail with the given status and title.
 */
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String title;

    protected ApiException(HttpStatus status, String title, String detail) {
        super(detail);
        this.status = status;
        this.title = title;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getTitle() {
        return title;
    }
}
