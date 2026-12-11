package com.studyspot.reservation.domain;

import java.util.List;

public enum ReservationStatus {
    PENDING,
    CONFIRMED,
    CANCELLED,
    NO_SHOW;

    public static final List<ReservationStatus> ACTIVE = List.of(PENDING, CONFIRMED);

    public boolean isActive() {
        return this == PENDING || this == CONFIRMED;
    }
}
