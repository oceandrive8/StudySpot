package com.studyspot.penalty.application.notification;

import java.util.UUID;

public class NotificationNotFoundException extends RuntimeException {
    public NotificationNotFoundException(UUID id) {
        super("Notification " + id + " not found");
    }
}