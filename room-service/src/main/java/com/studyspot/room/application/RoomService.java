package com.studyspot.room.application;

import com.studyspot.common.error.ConflictException;
import com.studyspot.common.error.NotFoundException;
import com.studyspot.room.domain.Equipment;
import com.studyspot.room.domain.OpeningHours;
import com.studyspot.room.domain.Room;
import com.studyspot.room.persistence.RoomEntity;
import com.studyspot.room.persistence.RoomPersistenceMapper;
import com.studyspot.room.persistence.RoomRepository;
import com.studyspot.room.persistence.RoomSpecifications;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Room use cases. Each public method is one transaction. */
@Service
@Transactional
public class RoomService {

    private final RoomRepository rooms;

    public RoomService(RoomRepository rooms) {
        this.rooms = rooms;
    }

    public Room create(RoomCommand command, List<EquipmentCommand> equipment) {
        if (rooms.existsByNameIgnoreCase(command.name().strip())) {
            throw new ConflictException("A room named '" + command.name().strip() + "' already exists");
        }
        Room room = Room.create(command.name(), command.floor(), command.capacity(), hours(command));
        if (equipment != null) {
            equipment.forEach(e -> room.addEquipment(e.type(), e.quantity()));
        }
        RoomEntity saved = rooms.saveAndFlush(RoomPersistenceMapper.toNewEntity(room));
        return RoomPersistenceMapper.toDomain(saved);
    }

    @Transactional(readOnly = true)
    public Room get(long id) {
        return RoomPersistenceMapper.toDomain(load(id));
    }

    public Room update(long id, RoomCommand command) {
        RoomEntity entity = load(id);
        if (rooms.existsByNameIgnoreCaseAndIdNot(command.name().strip(), id)) {
            throw new ConflictException("A room named '" + command.name().strip() + "' already exists");
        }
        Room room = RoomPersistenceMapper.toDomain(entity);
        room.changeDetails(command.name(), command.floor(), command.capacity(), hours(command));
        return save(room, entity);
    }

    public Room setActive(long id, boolean active) {
        RoomEntity entity = load(id);
        Room room = RoomPersistenceMapper.toDomain(entity);
        room.setActive(active);
        return save(room, entity);
    }

    /**
     * Paged search without N+1: query 1 selects one page of rooms (plus a count query),
     * query 2 loads the equipment of exactly those rooms with an entity graph.
     */
    @Transactional(readOnly = true)
    public Page<Room> search(RoomSearchCriteria criteria, Pageable pageable) {
        Page<RoomEntity> page = rooms.findAll(RoomSpecifications.matching(criteria), pageable);
        List<Long> ids = page.getContent().stream().map(RoomEntity::getId).toList();
        Map<Long, RoomEntity> withEquipment = ids.isEmpty() ? Map.of()
                : rooms.findAllWithEquipmentByIdIn(ids).stream()
                        .collect(Collectors.toMap(RoomEntity::getId, Function.identity()));
        return page.map(e -> RoomPersistenceMapper.toDomain(withEquipment.getOrDefault(e.getId(), e)));
    }

    public Equipment addEquipment(long roomId, EquipmentCommand command) {
        RoomEntity entity = load(roomId);
        Room room = RoomPersistenceMapper.toDomain(entity);
        room.addEquipment(command.type(), command.quantity());
        Room saved = save(room, entity);
        return saved.getEquipment().stream()
                .filter(e -> e.type() == command.type())
                .findFirst()
                .orElseThrow();
    }

    public void removeEquipment(long roomId, long equipmentId) {
        RoomEntity entity = load(roomId);
        Room room = RoomPersistenceMapper.toDomain(entity);
        room.removeEquipment(equipmentId);
        save(room, entity);
    }

    private RoomEntity load(long id) {
        return rooms.findWithEquipmentById(id).orElseThrow(() -> NotFoundException.of("Room", id));
    }

    private Room save(Room room, RoomEntity entity) {
        RoomPersistenceMapper.copyToEntity(room, entity);
        return RoomPersistenceMapper.toDomain(rooms.saveAndFlush(entity));
    }

    private static OpeningHours hours(RoomCommand command) {
        return new OpeningHours(command.openFrom(), command.openTo());
    }
}
