package com.studyspot.penalty.application;

import java.time.Instant;
import java.util.UUID;

public record NotificationView(UUID id, UUID userId, UUID reservationId,
                               String type, String message,
                               Instant createdAt, Instant readAt) { }