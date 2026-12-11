package com.studyspot.room.application;

import com.studyspot.room.domain.EquipmentType;

/** Optional search filters; a null field means "do not filter on it". */
public record RoomSearchCriteria(Integer minCapacity, Integer floor, EquipmentType equipmentType, Boolean active) {
}
