package com.studyspot.penalty.web.dto;

import java.time.Instant;
import java.util.UUID;

public record NotificationResponse(
        UUID id,
        UUID userId,
        UUID reservationId,
        String type,
        String message,
        Instant createdAt,
        Instant readAt
) {}