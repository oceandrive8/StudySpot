package com.studyspot.reservation.persistence.repository;

import com.studyspot.reservation.domain.ReservationStatus;
import com.studyspot.reservation.persistence.entity.ReservationEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ReservationRepository extends JpaRepository<ReservationEntity, Long> {

    long countByUserIdAndStatusIn(
            UUID userId,
            Collection<ReservationStatus> statuses
    );

    List<ReservationEntity> findByUserId(UUID userId);

    List<ReservationEntity> findByRoomIdAndStartTimeLessThanAndEndTimeGreaterThanAndStatusIn(
            Long roomId,
            Instant requestedEnd,
            Instant requestedStart,
            Collection<ReservationStatus> statuses
    );
}
