package com.studyspot.room.web.dto;

import com.studyspot.room.domain.EquipmentType;

public record EquipmentResponse(Long id, EquipmentType type, int quantity) {
}
