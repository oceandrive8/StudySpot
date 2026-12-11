package com.studyspot.identity.domain;

public class InvalidCredentialsException extends IdentityException {
    public InvalidCredentialsException() {
        super("Invalid email or password");
    }
}
