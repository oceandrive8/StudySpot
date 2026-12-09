package com.studyspot.room.web;

import com.studyspot.room.application.RoomService;
import com.studyspot.room.domain.Equipment;
import com.studyspot.room.web.dto.EquipmentRequest;
import com.studyspot.room.web.dto.EquipmentResponse;
import com.studyspot.room.web.mapper.RoomMapper;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/rooms/{roomId}/equipment")
@PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
public class EquipmentController {

    private final RoomService roomService;

    public EquipmentController(RoomService roomService) {
        this.roomService = roomService;
    }

    @PostMapping
    public ResponseEntity<EquipmentResponse> add(@PathVariable long roomId,
                                                 @Valid @RequestBody EquipmentRequest request) {
        Equipment added = roomService.addEquipment(roomId, RoomMapper.toCommand(request));
        return ResponseEntity.created(URI.create("/api/v1/rooms/" + roomId + "/equipment/" + added.id()))
                .body(RoomMapper.toResponse(added));
    }

    @DeleteMapping("/{equipmentId}")
    public ResponseEntity<Void> remove(@PathVariable long roomId, @PathVariable long equipmentId) {
        roomService.removeEquipment(roomId, equipmentId);
        return ResponseEntity.noContent().build();
    }
}
