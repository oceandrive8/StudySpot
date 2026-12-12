package com.studyspot.reservation.web.dto;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record CreateReservationRequest(
        @NotNull Long roomId,
        @NotNull Instant startTime,
        @NotNull Instant endTime) {
}
