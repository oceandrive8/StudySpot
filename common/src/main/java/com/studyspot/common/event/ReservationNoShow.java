package com.studyspot.common.event;

import java.util.UUID;

public record ReservationNoShow(UUID eventId, Long reservationId, UUID userId) {

    public static ReservationNoShow of(Long reservationId, UUID userId) {
        return new ReservationNoShow(UUID.randomUUID(), reservationId, userId);
    }
}
