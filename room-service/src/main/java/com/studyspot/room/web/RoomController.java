package com.studyspot.room.web;

import com.studyspot.room.application.RoomSearchCriteria;
import com.studyspot.room.application.RoomService;
import com.studyspot.room.domain.EquipmentType;
import com.studyspot.room.domain.Room;
import com.studyspot.room.web.dto.CreateRoomRequest;
import com.studyspot.room.web.dto.PageResponse;
import com.studyspot.room.web.dto.RoomResponse;
import com.studyspot.room.web.dto.SetActiveRequest;
import com.studyspot.room.web.dto.UpdateRoomRequest;
import com.studyspot.room.web.mapper.RoomMapper;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/rooms")
public class RoomController {

    private final RoomService roomService;

    public RoomController(RoomService roomService) {
        this.roomService = roomService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public ResponseEntity<RoomResponse> create(@Valid @RequestBody CreateRoomRequest request) {
        Room room = roomService.create(RoomMapper.toCommand(request), RoomMapper.toCommands(request.equipment()));
        return ResponseEntity.created(URI.create("/api/v1/rooms/" + room.getId()))
                .body(RoomMapper.toResponse(room));
    }

    /** Any logged-in user. Also called by reservation-service before a booking. */
    @GetMapping("/{id}")
    public RoomResponse get(@PathVariable long id) {
        return RoomMapper.toResponse(roomService.get(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public RoomResponse update(@PathVariable long id, @Valid @RequestBody UpdateRoomRequest request) {
        return RoomMapper.toResponse(roomService.update(id, RoomMapper.toCommand(request)));
    }

    @PatchMapping("/{id}/active")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public RoomResponse setActive(@PathVariable long id, @Valid @RequestBody SetActiveRequest request) {
        return RoomMapper.toResponse(roomService.setActive(id, request.active()));
    }

    /** Example: GET /api/v1/rooms?minCapacity=4&floor=2&equipmentType=PROJECTOR&active=true&page=0&size=10&sort=capacity,desc */
    @GetMapping
    public PageResponse<RoomResponse> search(@RequestParam(required = false) Integer minCapacity,
                                             @RequestParam(required = false) Integer floor,
                                             @RequestParam(required = false) EquipmentType equipmentType,
                                             @RequestParam(required = false) Boolean active,
                                             @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC)
                                             Pageable pageable) {
        RoomSearchCriteria criteria = new RoomSearchCriteria(minCapacity, floor, equipmentType, active);
        return PageResponse.of(roomService.search(criteria, pageable), RoomMapper::toResponse);
    }
}
