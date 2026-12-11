package com.studyspot.identity.domain;

public class EmailAlreadyUsedException extends IdentityException {
    public EmailAlreadyUsedException(String email) {
        super("Email is already registered: " + email);
    }
}
