package com.studyspot.reservation.messaging;

import com.studyspot.common.event.PenaltyCheckFailed;
import com.studyspot.common.event.PenaltyCheckPassed;
import com.studyspot.common.event.Topics;
import com.studyspot.reservation.domain.Reservation;
import com.studyspot.reservation.domain.ReservationStatus;
import com.studyspot.reservation.persistence.entity.ReservationEntity;
import com.studyspot.reservation.persistence.repository.ReservationRepository;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@KafkaListener(
        topics = Topics.PENALTY_EVENTS,
        groupId = "reservation-service"
)
public class PenaltyResponseListener {

    private final ReservationRepository repository;

    public PenaltyResponseListener(
            ReservationRepository repository
    ) {
        this.repository = repository;
    }

    @KafkaHandler
    @Transactional
    public void onPassed(PenaltyCheckPassed event) {

        repository.findById(event.reservationId())
                .ifPresent(entity -> {

                    if (!entity.getUserId().equals(event.userId())) {
                        return;
                    }

                    if (entity.getStatus() != ReservationStatus.PENDING) {
                        return;
                    }

                    Reservation reservation = entity.toDomain();

                    reservation.confirm();

                    entity.updateFromDomain(reservation);
                });
    }

    @KafkaHandler
    @Transactional
    public void onFailed(PenaltyCheckFailed event) {

        repository.findById(event.reservationId())
                .ifPresent(entity -> {

                    if (!entity.getUserId().equals(event.userId())) {
                        return;
                    }

                    if (entity.getStatus() != ReservationStatus.PENDING) {
                        return;
                    }

                    Reservation reservation = entity.toDomain();

                    reservation.cancel(event.reason());

                    entity.updateFromDomain(reservation);
                });
    }

    @KafkaHandler(isDefault = true)
    public void onUnknown(Object event) {
        // Ignore unrelated event types.
    }
}
