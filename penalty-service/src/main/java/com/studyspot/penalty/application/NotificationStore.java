package com.studyspot.penalty.application;

import java.util.UUID;

public interface NotificationStore {
    void add(UUID userId, UUID reservationId, String message);
}