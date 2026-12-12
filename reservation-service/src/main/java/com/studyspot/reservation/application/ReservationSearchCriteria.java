package com.studyspot.reservation.application;

import com.studyspot.reservation.domain.ReservationStatus;
import java.time.Instant;
import java.util.UUID;

public record ReservationSearchCriteria(
        Long roomId,
        UUID userId,
        ReservationStatus status,
        Instant from,
        Instant to) {
}
