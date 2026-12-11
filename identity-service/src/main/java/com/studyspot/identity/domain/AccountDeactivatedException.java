package com.studyspot.identity.domain;

public class AccountDeactivatedException extends IdentityException {
    public AccountDeactivatedException() {
        super("Account is deactivated");
    }
}
