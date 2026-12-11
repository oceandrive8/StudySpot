
package com.studyspot.reservation.web.dto;

import com.studyspot.reservation.persistence.entity.ReservationEntity;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ReservationResponse(

        Long id,

        UUID userId,

        Long roomId,

        Instant startTime,

        Instant endTime,

        String status,

        String reason,

        Instant createdAt,

        List<String> participants

) {

    public static ReservationResponse from(ReservationEntity entity) {
        return new ReservationResponse(
                entity.getId(),
                entity.getUserId(),
                entity.getRoomId(),
                entity.getStartTime(),
                entity.getEndTime(),
                entity.getStatus().name(),
                entity.getReason(),
                entity.getCreatedAt(),
                entity.getParticipants().stream()
                        .map(participant -> participant.getName())
                        .toList()
        );
    }
}
