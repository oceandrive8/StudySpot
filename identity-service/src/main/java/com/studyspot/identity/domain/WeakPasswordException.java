package com.studyspot.identity.domain;

public class WeakPasswordException extends IdentityException {
    public WeakPasswordException(String message) {
        super(message);
    }
}
