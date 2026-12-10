package com.studyspot.common.event;

import java.util.UUID;

public record ReservationCancelled(UUID eventId, Long reservationId, UUID userId, String reason) {

    public static ReservationCancelled of(Long reservationId, UUID userId, String reason) {
        return new ReservationCancelled(UUID.randomUUID(), reservationId, userId, reason);
    }
}
