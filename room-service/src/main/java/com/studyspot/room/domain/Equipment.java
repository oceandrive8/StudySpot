package com.studyspot.room.domain;

import com.studyspot.common.error.BusinessRuleException;

/**
 * One kind of equipment in a room, with how many pieces there are.
 * {@code id} is null until the equipment is saved.
 */
public record Equipment(Long id, EquipmentType type, int quantity) {

    public Equipment {
        if (type == null) {
            throw new BusinessRuleException("Equipment type is required");
        }
        if (quantity < 1) {
            throw new BusinessRuleException("Equipment quantity must be at least 1");
        }
    }

    public static Equipment newEquipment(EquipmentType type, int quantity) {
        return new Equipment(null, type, quantity);
    }
}
