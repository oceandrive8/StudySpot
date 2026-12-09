package com.studyspot.penalty.application;

import com.studyspot.penalty.domain.PenaltyReason;
import java.time.Instant;
import java.util.UUID;

public record RecordView(Long id, UUID userId, UUID reservationId, PenaltyReason reason,
                         int points, Instant createdAt, Instant expiresAt) { }