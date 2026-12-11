package com.studyspot.penalty.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PenaltyAccountTest {

    private static final Instant T0 = Instant.parse("2026-12-10T10:00:00Z");

    private final PenaltyAccount account = PenaltyAccount.open(UUID.randomUUID());
    private long nextReservationId = 1;

    private static Clock at(Instant instant) {
        return Clock.fixed(instant, ZoneOffset.UTC);
    }

    private static Instant daysAfterT0(long days) {
        return T0.plus(Duration.ofDays(days));
    }

    private void noShowAt(Instant when) {
        account.addNoShow(nextReservationId++, UUID.randomUUID(), at(when));
    }

    // ---------- rule: a no-show adds 1 point, active for 30 days ----------

    @Test
    void newAccountHasNoPointsAndIsNotBlocked() {
        assertThat(account.activePoints(T0)).isEqualTo(PenaltyPoints.ZERO);
        assertThat(account.isBlocked(T0)).isFalse();
        assertThat(account.checkBooking(T0).allowed()).isTrue();
    }

    @Test
    void noShowAddsOnePointThatExpiresAfter30Days() {
        noShowAt(T0);

        PenaltyRecord record = account.records().get(0);
        assertThat(record.points()).isEqualTo(1);
        assertThat(record.reason()).isEqualTo(PenaltyReason.NO_SHOW);
        assertThat(record.expiresAt()).isEqualTo(daysAfterT0(30));
        assertThat(account.activePoints(T0)).isEqualTo(PenaltyPoints.of(1));
    }

    @Test
    void pointIsActiveUntilItsExpiryInstant() {
        noShowAt(T0);

        assertThat(account.activePoints(daysAfterT0(30).minusSeconds(1))).isEqualTo(PenaltyPoints.of(1));
        assertThat(account.activePoints(daysAfterT0(30))).isEqualTo(PenaltyPoints.ZERO);
    }

    // ---------- rule: 3 active points block the account for 7 days ----------

    @Test
    void twoPointsDoNotBlock() {
        noShowAt(T0);
        noShowAt(T0);

        assertThat(account.activePoints(T0)).isEqualTo(PenaltyPoints.of(2));
        assertThat(account.isBlocked(T0)).isFalse();
        assertThat(account.blockedUntil()).isNull();
    }

    @Test
    void thirdActivePointBlocksFor7Days() {
        noShowAt(T0);
        noShowAt(T0);
        noShowAt(T0);

        assertThat(account.blockedUntil()).isEqualTo(daysAfterT0(7));
        assertThat(account.isBlocked(T0)).isTrue();
        assertThat(account.isBlocked(daysAfterT0(6))).isTrue();
    }

    @Test
    void expiredPointsDoNotCountTowardsTheBlock() {
        noShowAt(T0);
        noShowAt(T0);
        noShowAt(daysAfterT0(31));   // the first two points have expired by now

        assertThat(account.activePoints(daysAfterT0(31))).isEqualTo(PenaltyPoints.of(1));
        assertThat(account.isBlocked(daysAfterT0(31))).isFalse();
    }

    // ---------- rule: a blocked student fails the check until blockedUntil passes ----------

    @Test
    void blockedStudentFailsTheCheckWithReasonAndDate() {
        noShowAt(T0);
        noShowAt(T0);
        noShowAt(T0);

        BookingCheck check = account.checkBooking(daysAfterT0(1));

        assertThat(check.allowed()).isFalse();
        assertThat(check.blockedUntil()).isEqualTo(daysAfterT0(7));
        assertThat(check.reason()).isNotBlank();
    }

    @Test
    void studentPassesAgainWhenTheBlockHasPassed() {
        noShowAt(T0);
        noShowAt(T0);
        noShowAt(T0);

        assertThat(account.checkBooking(daysAfterT0(7)).allowed()).isTrue();
    }

    @Test
    void anotherNoShowAfterTheBlockBlocksAgainBecausePointsAreStillActive() {
        noShowAt(T0);
        noShowAt(T0);
        noShowAt(T0);

        noShowAt(daysAfterT0(8));    // block is over, 3 points still active, now 4

        assertThat(account.activePoints(daysAfterT0(8))).isEqualTo(PenaltyPoints.of(4));
        assertThat(account.blockedUntil()).isEqualTo(daysAfterT0(15));
        assertThat(account.isBlocked(daysAfterT0(9))).isTrue();
    }

    // ---------- idempotency ----------

    @Test
    void sameEventProcessedTwiceAddsOnlyOnePoint() {
        Long reservationId = 1L;
        UUID eventId = UUID.randomUUID();

        boolean first = account.addNoShow(reservationId, eventId, at(T0));
        boolean second = account.addNoShow(reservationId, eventId, at(T0));

        assertThat(first).isTrue();
        assertThat(second).isFalse();
        assertThat(account.records()).hasSize(1);
        assertThat(account.activePoints(T0)).isEqualTo(PenaltyPoints.of(1));
    }

    // ---------- forgive ----------

    @Test
    void forgiveRemovesActivePointsAndLiftsTheBlock() {
        noShowAt(T0);
        noShowAt(T0);
        noShowAt(T0);

        PenaltyPoints removed = account.forgive(at(daysAfterT0(1)));

        assertThat(removed).isEqualTo(PenaltyPoints.of(3));
        assertThat(account.activePoints(daysAfterT0(1))).isEqualTo(PenaltyPoints.ZERO);
        assertThat(account.blockedUntil()).isNull();
        assertThat(account.checkBooking(daysAfterT0(1)).allowed()).isTrue();
    }

    @Test
    void forgiveKeepsTheHistory() {
        noShowAt(T0);
        noShowAt(T0);

        account.forgive(at(daysAfterT0(1)));

        assertThat(account.records()).hasSize(2);
    }
}