
package com.studyspot.identity.domain;

import java.util.UUID;

public class UserNotFoundException extends IdentityException {

    public UserNotFoundException(UUID id) {
        super("User not found: " + id);
    }
}
