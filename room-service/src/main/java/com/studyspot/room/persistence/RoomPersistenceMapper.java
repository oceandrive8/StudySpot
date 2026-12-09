package com.studyspot.room.persistence;

import com.studyspot.room.domain.Equipment;
import com.studyspot.room.domain.OpeningHours;
import com.studyspot.room.domain.Room;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Converts between the domain model (Room) and JPA entities. */
public final class RoomPersistenceMapper {

    private RoomPersistenceMapper() {
    }

    public static Room toDomain(RoomEntity entity) {
        return Room.restore(
                entity.getId(),
                entity.getName(),
                entity.getFloor(),
                entity.getCapacity(),
                entity.isActive(),
                new OpeningHours(entity.getOpenFrom(), entity.getOpenTo()),
                entity.getEquipment().stream()
                        .map(e -> new Equipment(e.getId(), e.getType(), e.getQuantity()))
                        .toList());
    }

    public static RoomEntity toNewEntity(Room room) {
        RoomEntity entity = new RoomEntity(room.getName(), room.getFloor(), room.getCapacity(), room.isActive(),
                room.getOpeningHours().openFrom(), room.getOpeningHours().openTo());
        room.getEquipment().forEach(e -> entity.addEquipment(new EquipmentEntity(e.type(), e.quantity())));
        return entity;
    }

    /** Copies the domain state onto an already managed entity (fields and equipment list). */
    public static void copyToEntity(Room room, RoomEntity entity) {
        entity.setName(room.getName());
        entity.setFloor(room.getFloor());
        entity.setCapacity(room.getCapacity());
        entity.setActive(room.isActive());
        entity.setOpenFrom(room.getOpeningHours().openFrom());
        entity.setOpenTo(room.getOpeningHours().openTo());

        Map<Long, Equipment> kept = room.getEquipment().stream()
                .filter(e -> e.id() != null)
                .collect(Collectors.toMap(Equipment::id, Function.identity()));
        Set<Long> keptIds = kept.keySet();

        entity.getEquipment().removeIf(e -> !keptIds.contains(e.getId()));
        entity.getEquipment().forEach(e -> e.setQuantity(kept.get(e.getId()).quantity()));
        room.getEquipment().stream()
                .filter(e -> e.id() == null)
                .forEach(e -> entity.addEquipment(new EquipmentEntity(e.type(), e.quantity())));
    }
}
