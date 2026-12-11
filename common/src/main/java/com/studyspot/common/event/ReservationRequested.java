package com.studyspot.common.event;

import java.time.Instant;
import java.util.UUID;

public record ReservationRequested(UUID eventId, Long reservationId, UUID userId, Long roomId,
                                   Instant startTime, Instant endTime) {

    public static ReservationRequested of(Long reservationId, UUID userId, Long roomId,
                                          Instant startTime, Instant endTime) {
        return new ReservationRequested(UUID.randomUUID(), reservationId, userId, roomId, startTime, endTime);
    }
}
