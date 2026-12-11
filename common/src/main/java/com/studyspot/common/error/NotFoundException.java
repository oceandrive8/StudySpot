package com.studyspot.common.error;

import org.springframework.http.HttpStatus;

/** 404: the requested resource does not exist. */
public class NotFoundException extends ApiException {

    public NotFoundException(String detail) {
        super(HttpStatus.NOT_FOUND, "Resource not found", detail);
    }

    public static NotFoundException of(String resource, Object id) {
        return new NotFoundException(resource + " with id " + id + " not found");
    }
}
