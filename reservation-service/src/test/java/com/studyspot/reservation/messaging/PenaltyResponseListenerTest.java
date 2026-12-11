
package com.studyspot.reservation.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.studyspot.common.event.PenaltyCheckFailed;
import com.studyspot.common.event.PenaltyCheckPassed;
import com.studyspot.reservation.domain.ReservationStatus;
import com.studyspot.reservation.persistence.entity.ReservationEntity;
import com.studyspot.reservation.persistence.repository.ReservationRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class PenaltyResponseListenerTest {

    private static final Long RESERVATION_ID = 42L;

    private static final UUID USER_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000001");

    private static final Instant START =
            Instant.parse("2026-12-15T10:00:00Z");

    private static final Instant END =
            Instant.parse("2026-12-15T11:00:00Z");

    @Mock
    private ReservationRepository repository;

    private PenaltyResponseListener listener;

    @BeforeEach
    void setUp() {
        listener = new PenaltyResponseListener(repository);
    }

    @Test
    void passedPenaltyCheckConfirmsReservation() {
        ReservationEntity entity = pendingReservation();

        when(repository.findById(RESERVATION_ID))
                .thenReturn(Optional.of(entity));

        listener.onPassed(
                PenaltyCheckPassed.of(RESERVATION_ID, USER_ID)
        );

        assertThat(entity.getStatus())
                .isEqualTo(ReservationStatus.CONFIRMED);

        verify(repository).findById(RESERVATION_ID);
    }

    @Test
    void failedPenaltyCheckCancelsReservation() {
        ReservationEntity entity = pendingReservation();

        when(repository.findById(RESERVATION_ID))
                .thenReturn(Optional.of(entity));

        listener.onFailed(
                PenaltyCheckFailed.of(
                        RESERVATION_ID,
                        USER_ID,
                        "Student has active penalties"
                )
        );

        assertThat(entity.getStatus())
                .isEqualTo(ReservationStatus.CANCELLED);

        assertThat(entity.getReason())
                .isEqualTo("Student has active penalties");

        verify(repository).findById(RESERVATION_ID);
    }

    @Test
    void passedEventForDifferentUserIsIgnored() {
        ReservationEntity entity = pendingReservation();

        UUID differentUser = UUID.randomUUID();

        when(repository.findById(RESERVATION_ID))
                .thenReturn(Optional.of(entity));

        listener.onPassed(
                PenaltyCheckPassed.of(RESERVATION_ID, differentUser)
        );

        assertThat(entity.getStatus())
                .isEqualTo(ReservationStatus.PENDING);
    }

    @Test
    void duplicatePassedEventDoesNotChangeConfirmedReservation() {
        ReservationEntity entity = pendingReservation();

        ReflectionTestUtils.setField(
                entity,
                "status",
                ReservationStatus.CONFIRMED
        );

        when(repository.findById(RESERVATION_ID))
                .thenReturn(Optional.of(entity));

        listener.onPassed(
                PenaltyCheckPassed.of(RESERVATION_ID, USER_ID)
        );

        assertThat(entity.getStatus())
                .isEqualTo(ReservationStatus.CONFIRMED);
    }

    @Test
    void eventForMissingReservationIsIgnored() {
        when(repository.findById(RESERVATION_ID))
                .thenReturn(Optional.empty());

        listener.onPassed(
                PenaltyCheckPassed.of(RESERVATION_ID, USER_ID)
        );

        verify(repository).findById(RESERVATION_ID);
    }

    private ReservationEntity pendingReservation() {
        try {
            var constructor = ReservationEntity.class.getDeclaredConstructor();
            constructor.setAccessible(true);

            ReservationEntity entity = constructor.newInstance();

            ReflectionTestUtils.setField(entity, "id", RESERVATION_ID);
            ReflectionTestUtils.setField(entity, "userId", USER_ID);
            ReflectionTestUtils.setField(entity, "roomId", 1L);
            ReflectionTestUtils.setField(entity, "startTime", START);
            ReflectionTestUtils.setField(entity, "endTime", END);
            ReflectionTestUtils.setField(
                    entity,
                    "status",
                    ReservationStatus.PENDING
            );
            ReflectionTestUtils.setField(
                    entity,
                    "createdAt",
                    Instant.now()
            );

            return entity;

        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(
                    "Could not create ReservationEntity for test", e
            );
        }
    }
}
