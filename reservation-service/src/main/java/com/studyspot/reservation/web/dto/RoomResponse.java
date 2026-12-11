
package com.studyspot.reservation.web.dto;

import java.time.LocalTime;
import java.util.List;

public record RoomResponse(

        Long id,

        String name,

        int floor,

        int capacity,

        boolean active,

        LocalTime openFrom,

        LocalTime openTo,

        List<Object> equipment

) {
}
