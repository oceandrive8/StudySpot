package com.studyspot.identity.domain;

public class UserNotFoundException extends IdentityException {
    public UserNotFoundException(long id) {
        super("User not found: " + id);
    }
}
