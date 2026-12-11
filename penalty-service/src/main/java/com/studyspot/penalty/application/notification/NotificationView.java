package com.studyspot.penalty.application.notification;

import java.time.Instant;
import java.util.UUID;

public record NotificationView(UUID id, UUID userId, Long reservationId,
                               String type, String message,
                               Instant createdAt, Instant readAt) { }