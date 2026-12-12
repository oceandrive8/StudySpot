package com.studyspot.reservation.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.studyspot.common.error.BusinessRuleException;
import com.studyspot.common.error.ConflictException;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReservationTest {

    private static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");
    private static final Instant TOMORROW = NOW.plusSeconds(24 * 3600);
    private static final UUID STUDENT = UUID.randomUUID();

    private static Reservation newReservation() {
        return Reservation.create(STUDENT, 2L, new TimeRange(TOMORROW, TOMORROW.plusSeconds(3600)), NOW);
    }

    @Test
    void newReservationIsPending() {
        Reservation r = newReservation();
        assertThat(r.getStatus()).isEqualTo(ReservationStatus.PENDING);
        assertThat(r.isOwnedBy(STUDENT)).isTrue();
    }

    @Test
    void cannotBookInThePast() {
        TimeRange yesterday = new TimeRange(NOW.minusSeconds(7200), NOW.minusSeconds(3600));
        assertThatThrownBy(() -> Reservation.create(STUDENT, 2L, yesterday, NOW))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void limitOfThreeActiveReservations() {
        Reservation.checkActiveLimit(2);
        assertThatThrownBy(() -> Reservation.checkActiveLimit(3)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void pendingCanBeConfirmed() {
        Reservation r = newReservation();
        r.confirm();
        assertThat(r.getStatus()).isEqualTo(ReservationStatus.CONFIRMED);
    }

    @Test
    void cancelledCannotBeConfirmed() {
        Reservation r = newReservation();
        r.cancel("Student is blocked");
        assertThat(r.getReason()).isEqualTo("Student is blocked");
        assertThatThrownBy(r::confirm).isInstanceOf(ConflictException.class);
    }

    @Test
    void cannotCancelTwice() {
        Reservation r = newReservation();
        r.cancel("first");
        assertThatThrownBy(() -> r.cancel("second")).isInstanceOf(ConflictException.class);
    }

    @Test
    void noShowOnlyWhenConfirmedAndStarted() {
        Reservation r = newReservation();
        assertThatThrownBy(() -> r.markNoShow(TOMORROW.plusSeconds(60))).isInstanceOf(ConflictException.class);

        r.confirm();
        assertThatThrownBy(() -> r.markNoShow(NOW)).isInstanceOf(BusinessRuleException.class);

        r.markNoShow(TOMORROW.plusSeconds(60));
        assertThat(r.getStatus()).isEqualTo(ReservationStatus.NO_SHOW);
    }

    @Test
    void participants() {
        Reservation r = newReservation();
        r.addParticipant("Aruzhan", 6);
        assertThat(r.getParticipants()).hasSize(1);
        assertThatThrownBy(() -> r.addParticipant("aruzhan", 6)).isInstanceOf(ConflictException.class);
    }

    @Test
    void participantsCannotExceedRoomCapacity() {
        Reservation r = newReservation();
        r.addParticipant("Aruzhan", 3);
        r.addParticipant("Dias", 3);

        assertThatThrownBy(() -> r.addParticipant("Madi", 3)).isInstanceOf(BusinessRuleException.class);
        assertThat(r.getParticipants()).hasSize(2);
    }
}
