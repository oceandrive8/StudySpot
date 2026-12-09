package com.studyspot.room.web.dto;

import java.time.LocalTime;
import java.util.List;

/**
 * Room as returned by the API. This is also the contract reservation-service (B) reads
 * from GET /api/v1/rooms/{id}: it rejects a booking when {@code active} is false or
 * {@code capacity} is too small, and can check the time range against openFrom/openTo.
 */
public record RoomResponse(
        Long id,
        String name,
        int floor,
        int capacity,
        boolean active,
        LocalTime openFrom,
        LocalTime openTo,
        List<EquipmentResponse> equipment) {
}
