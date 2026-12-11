package com.studyspot.room.web.mapper;

import com.studyspot.room.application.EquipmentCommand;
import com.studyspot.room.application.RoomCommand;
import com.studyspot.room.domain.Equipment;
import com.studyspot.room.domain.Room;
import com.studyspot.room.web.dto.CreateRoomRequest;
import com.studyspot.room.web.dto.EquipmentRequest;
import com.studyspot.room.web.dto.EquipmentResponse;
import com.studyspot.room.web.dto.RoomResponse;
import com.studyspot.room.web.dto.UpdateRoomRequest;
import java.util.List;

/** Web DTO <-> application command / domain conversions. */
public final class RoomMapper {

    private RoomMapper() {
    }

    public static RoomCommand toCommand(CreateRoomRequest r) {
        return new RoomCommand(r.name(), r.floor(), r.capacity(), r.openFrom(), r.openTo());
    }

    public static RoomCommand toCommand(UpdateRoomRequest r) {
        return new RoomCommand(r.name(), r.floor(), r.capacity(), r.openFrom(), r.openTo());
    }

    public static EquipmentCommand toCommand(EquipmentRequest r) {
        return new EquipmentCommand(r.type(), r.quantity());
    }

    public static List<EquipmentCommand> toCommands(List<EquipmentRequest> list) {
        return list == null ? List.of() : list.stream().map(RoomMapper::toCommand).toList();
    }

    public static RoomResponse toResponse(Room room) {
        return new RoomResponse(room.getId(), room.getName(), room.getFloor(), room.getCapacity(), room.isActive(),
                room.getOpeningHours().openFrom(), room.getOpeningHours().openTo(),
                room.getEquipment().stream().map(RoomMapper::toResponse).toList());
    }

    public static EquipmentResponse toResponse(Equipment e) {
        return new EquipmentResponse(e.id(), e.type(), e.quantity());
    }
}
