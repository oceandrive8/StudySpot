
package com.studyspot.reservation.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public record CreateReservationRequest(

        @NotNull
        @Positive
        Long roomId,

        @NotNull
        Instant startTime,

        @NotNull
        Instant endTime,

        @Size(max = 19)
        List<@NotBlank @Size(max = 100) String> participants

) {
}
