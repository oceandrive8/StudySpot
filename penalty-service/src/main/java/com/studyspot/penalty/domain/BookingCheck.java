package com.studyspot.penalty.domain;

import java.time.Instant;

/* Result of the penalty check for a new reservation.
 * When not allowed, reason and blockedUntil go into the PenaltyCheckFailed event. */
public record BookingCheck(boolean allowed, String reason, Instant blockedUntil) {

    public static BookingCheck passed() {
        return new BookingCheck(true, null, null);
    }

    public static BookingCheck blocked(Instant blockedUntil) {
        return new BookingCheck(false, "Account is blocked until " + blockedUntil, blockedUntil);
    }
}