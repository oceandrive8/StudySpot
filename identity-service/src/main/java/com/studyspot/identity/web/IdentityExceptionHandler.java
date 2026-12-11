package com.studyspot.identity.web;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.studyspot.identity.domain.AccountDeactivatedException;
import com.studyspot.identity.domain.EmailAlreadyUsedException;
import com.studyspot.identity.domain.IdentityException;
import com.studyspot.identity.domain.InvalidCredentialsException;
import com.studyspot.identity.domain.InvalidRoleChangeException;
import com.studyspot.identity.domain.UserNotFoundException;
import com.studyspot.identity.domain.WeakPasswordException;

@RestControllerAdvice(basePackageClasses = IdentityExceptionHandler.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class IdentityExceptionHandler {
    @ExceptionHandler(IdentityException.class)
    public ProblemDetail handle(IdentityException ex) {
        HttpStatus status = switch (ex) {
            case InvalidCredentialsException e -> HttpStatus.UNAUTHORIZED;
            case AccountDeactivatedException e -> HttpStatus.FORBIDDEN;
            case UserNotFoundException e -> HttpStatus.NOT_FOUND;
            case EmailAlreadyUsedException e -> HttpStatus.CONFLICT;
            case WeakPasswordException e -> HttpStatus.BAD_REQUEST;
            case InvalidRoleChangeException e -> HttpStatus.UNPROCESSABLE_ENTITY;
            default -> HttpStatus.BAD_REQUEST;
        };
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, ex.getMessage());
        problem.setTitle(status.getReasonPhrase());
        return problem;
    }
}
