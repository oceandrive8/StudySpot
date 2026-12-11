package com.studyspot.room.web.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalTime;
import java.util.List;

public record CreateRoomRequest(
        @NotBlank @Size(max = 100) String name,
        @NotNull Integer floor,
        @NotNull @Min(1) Integer capacity,
        @NotNull LocalTime openFrom,
        @NotNull LocalTime openTo,
        List<@Valid EquipmentRequest> equipment) {
}
