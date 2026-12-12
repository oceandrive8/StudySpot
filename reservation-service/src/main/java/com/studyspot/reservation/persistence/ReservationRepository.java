package com.studyspot.reservation.persistence;

import com.studyspot.reservation.domain.ReservationStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ReservationRepository
        extends JpaRepository<ReservationEntity, Long>, JpaSpecificationExecutor<ReservationEntity> {

    @EntityGraph(attributePaths = "participants")
    Optional<ReservationEntity> findWithParticipantsById(Long id);

    @EntityGraph(attributePaths = "participants")
    List<ReservationEntity> findByUserIdOrderByStartTimeDesc(UUID userId);

    long countByUserIdAndStatusIn(UUID userId, Collection<ReservationStatus> statuses);

    boolean existsByRoomIdAndStatusInAndStartTimeLessThanAndEndTimeGreaterThan(
            Long roomId, Collection<ReservationStatus> statuses, Instant end, Instant start);
}
