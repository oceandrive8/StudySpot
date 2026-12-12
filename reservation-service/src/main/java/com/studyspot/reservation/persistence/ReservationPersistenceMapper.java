package com.studyspot.reservation.persistence;

import com.studyspot.reservation.domain.Participant;
import com.studyspot.reservation.domain.Reservation;
import com.studyspot.reservation.domain.TimeRange;
import java.util.HashSet;
import java.util.Set;

public final class ReservationPersistenceMapper {

    private ReservationPersistenceMapper() {
    }

    public static Reservation toDomain(ReservationEntity entity) {
        return new Reservation(
                entity.getId(),
                entity.getUserId(),
                entity.getRoomId(),
                new TimeRange(entity.getStartTime(), entity.getEndTime()),
                entity.getStatus(),
                entity.getReason(),
                entity.getCreatedAt(),
                entity.getParticipants().stream()
                        .map(p -> new Participant(p.getId(), p.getName()))
                        .toList());
    }

    public static ReservationEntity toNewEntity(Reservation reservation) {
        ReservationEntity entity = new ReservationEntity(
                reservation.getUserId(),
                reservation.getRoomId(),
                reservation.getTime().start(),
                reservation.getTime().end(),
                reservation.getStatus(),
                reservation.getReason(),
                reservation.getCreatedAt());
        reservation.getParticipants()
                .forEach(p -> entity.addParticipant(new ReservationParticipantEntity(p.name())));
        return entity;
    }

    public static void copyToEntity(Reservation reservation, ReservationEntity entity) {
        entity.setStatus(reservation.getStatus());
        entity.setReason(reservation.getReason());

        Set<String> existing = new HashSet<>();
        entity.getParticipants().forEach(p -> existing.add(p.getName()));
        reservation.getParticipants().stream()
                .filter(p -> !existing.contains(p.name()))
                .forEach(p -> entity.addParticipant(new ReservationParticipantEntity(p.name())));
    }
}
