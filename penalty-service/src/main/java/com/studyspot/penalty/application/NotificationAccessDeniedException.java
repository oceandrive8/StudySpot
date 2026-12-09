package com.studyspot.penalty.application;

import java.util.UUID;

public class NotificationAccessDeniedException extends RuntimeException {
    public NotificationAccessDeniedException(UUID id) {
        super("Notification " + id + " belongs to another user");
    }
}