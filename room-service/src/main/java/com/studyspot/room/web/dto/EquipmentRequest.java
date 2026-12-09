package com.studyspot.room.web.dto;

import com.studyspot.room.domain.EquipmentType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record EquipmentRequest(@NotNull EquipmentType type, @NotNull @Min(1) Integer quantity) {
}
