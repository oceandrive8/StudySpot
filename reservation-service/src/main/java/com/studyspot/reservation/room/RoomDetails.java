package com.studyspot.reservation.room;

import java.time.LocalTime;

public record RoomDetails(
        Long id,
        String name,
        int capacity,
        boolean active,
        LocalTime openFrom,
        LocalTime openTo) {
}
