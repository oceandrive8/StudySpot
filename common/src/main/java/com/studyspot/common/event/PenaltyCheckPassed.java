package com.studyspot.common.event;

import java.util.UUID;

public record PenaltyCheckPassed(UUID eventId, Long reservationId, UUID userId) {

    public static PenaltyCheckPassed of(Long reservationId, UUID userId) {
        return new PenaltyCheckPassed(UUID.randomUUID(), reservationId, userId);
    }
}
