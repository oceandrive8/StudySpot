package com.studyspot.reservation.web.dto;

import com.studyspot.reservation.domain.Participant;
import com.studyspot.reservation.domain.Reservation;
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
        List<String> participants) {

    public static ReservationResponse from(Reservation reservation) {
        return new ReservationResponse(
                reservation.getId(),
                reservation.getUserId(),
                reservation.getRoomId(),
                reservation.getTime().start(),
                reservation.getTime().end(),
                reservation.getStatus().name(),
                reservation.getReason(),
                reservation.getCreatedAt(),
                reservation.getParticipants().stream().map(Participant::name).toList());
    }
}
