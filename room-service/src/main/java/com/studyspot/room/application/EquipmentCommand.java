package com.studyspot.room.application;

import com.studyspot.room.domain.EquipmentType;

public record EquipmentCommand(EquipmentType type, int quantity) {
}
