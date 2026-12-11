package com.studyspot.penalty.web.dto;

import com.studyspot.penalty.domain.PenaltyReason;
import java.time.Instant;
import java.util.UUID;

public record PenaltyRecordResponse(
        Long id,
        UUID userId,
        Long reservationId,
        PenaltyReason reason,
        int points,
        Instant createdAt,
        Instant expiresAt
) {}