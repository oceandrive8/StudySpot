package com.studyspot.common.event;

import java.util.UUID;

public record PenaltyCheckFailed(UUID eventId, Long reservationId, UUID userId, String reason) {

    public static PenaltyCheckFailed of(Long reservationId, UUID userId, String reason) {
        return new PenaltyCheckFailed(UUID.randomUUID(), reservationId, userId, reason);
    }
}
