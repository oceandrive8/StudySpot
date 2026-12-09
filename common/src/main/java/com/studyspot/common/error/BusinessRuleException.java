package com.studyspot.common.error;

import org.springframework.http.HttpStatus;

/** 422: the request is well-formed but breaks a domain rule. */
public class BusinessRuleException extends ApiException {

    public BusinessRuleException(String detail) {
        super(HttpStatus.UNPROCESSABLE_CONTENT, "Business rule violated", detail);
    }
}
