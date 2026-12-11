package com.studyspot.identity.domain;

public class InvalidRoleChangeException extends IdentityException {
    public InvalidRoleChangeException(String message) {
        super(message);
    }
}
