package com.studyspot.room.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.studyspot.common.error.BusinessRuleException;
import com.studyspot.common.error.ConflictException;
import com.studyspot.common.error.NotFoundException;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RoomTest {

    private static final OpeningHours HOURS = new OpeningHours(LocalTime.of(8, 0), LocalTime.of(22, 0));

    @Test
    void newRoomIsActive() {
        Room room = Room.create("Room A", 1, 4, HOURS);
        assertThat(room.isActive()).isTrue();
        assertThat(room.getEquipment()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, -10})
    void capacityMustBeAtLeastOne(int capacity) {
        assertThatThrownBy(() -> Room.create("Room A", 1, capacity, HOURS))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("capacity");
    }

    @Test
    void capacityOneIsAllowed() {
        assertThat(Room.create("Single", 1, 1, HOURS).getCapacity()).isEqualTo(1);
    }

    @Test
    void nameIsRequiredAndTrimmed() {
        assertThatThrownBy(() -> Room.create("  ", 1, 4, HOURS)).isInstanceOf(BusinessRuleException.class);
        assertThat(Room.create("  Room A  ", 1, 4, HOURS).getName()).isEqualTo("Room A");
    }

    @Test
    void updateAppliesTheSameRules() {
        Room room = Room.create("Room A", 1, 4, HOURS);
        assertThatThrownBy(() -> room.changeDetails("Room A", 1, 0, HOURS))
                .isInstanceOf(BusinessRuleException.class);
        assertThat(room.getCapacity()).isEqualTo(4);
    }

    @Test
    void inactiveRoomCannotBeBooked() {
        Room room = Room.create("Room A", 1, 4, HOURS);
        assertThat(room.isBookableFor(3)).isTrue();

        room.deactivate();

        assertThat(room.isActive()).isFalse();
        assertThat(room.isBookableFor(3)).isFalse();
    }

    @Test
    void roomCannotBeBookedAboveCapacity() {
        Room room = Room.create("Room A", 1, 4, HOURS);
        assertThat(room.isBookableFor(4)).isTrue();
        assertThat(room.isBookableFor(5)).isFalse();
    }

    @Test
    void equipmentTypeCanBeAddedOnlyOnce() {
        Room room = Room.create("Room A", 1, 4, HOURS);
        room.addEquipment(EquipmentType.PROJECTOR, 1);

        assertThatThrownBy(() -> room.addEquipment(EquipmentType.PROJECTOR, 2))
                .isInstanceOf(ConflictException.class);
        assertThat(room.getEquipment()).hasSize(1);
    }

    @Test
    void equipmentQuantityMustBePositive() {
        Room room = Room.create("Room A", 1, 4, HOURS);
        assertThatThrownBy(() -> room.addEquipment(EquipmentType.MONITOR, 0))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void removeEquipmentById() {
        Room room = Room.restore(5L, "Room A", 1, 4, true, HOURS,
                List.of(new Equipment(10L, EquipmentType.PROJECTOR, 1), new Equipment(11L, EquipmentType.MONITOR, 2)));

        room.removeEquipment(10L);

        assertThat(room.getEquipment()).extracting(Equipment::type).containsExactly(EquipmentType.MONITOR);
        assertThatThrownBy(() -> room.removeEquipment(99L)).isInstanceOf(NotFoundException.class);
    }
}
