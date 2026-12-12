package com.studyspot.reservation.web;

import com.studyspot.reservation.application.ReservationSearchCriteria;
import com.studyspot.reservation.application.ReservationService;
import com.studyspot.reservation.domain.ReservationStatus;
import com.studyspot.reservation.domain.TimeRange;
import com.studyspot.reservation.web.dto.AddParticipantRequest;
import com.studyspot.reservation.web.dto.CancelReservationRequest;
import com.studyspot.reservation.web.dto.CreateReservationRequest;
import com.studyspot.reservation.web.dto.PageResponse;
import com.studyspot.reservation.web.dto.ReservationResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reservations")
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @PostMapping
    public ResponseEntity<ReservationResponse> create(
            @Valid @RequestBody CreateReservationRequest request,
            Authentication authentication) {
        TimeRange time = new TimeRange(request.startTime(), request.endTime());
        var reservation = reservationService.create(userId(authentication), request.roomId(), time);
        return ResponseEntity.created(URI.create("/api/v1/reservations/" + reservation.getId()))
                .body(ReservationResponse.from(reservation));
    }

    @GetMapping("/my")
    public List<ReservationResponse> listMine(Authentication authentication) {
        return reservationService.listMine(userId(authentication)).stream()
                .map(ReservationResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    public ReservationResponse get(@PathVariable long id, Authentication authentication) {
        return ReservationResponse.from(
                reservationService.get(id, userId(authentication), privileged(authentication)));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public PageResponse<ReservationResponse> search(
            @RequestParam(required = false) Long roomId,
            @RequestParam(required = false) UUID userId,
            @RequestParam(required = false) ReservationStatus status,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to,
            @PageableDefault(size = 20, sort = "startTime", direction = Sort.Direction.DESC) Pageable pageable) {
        var criteria = new ReservationSearchCriteria(roomId, userId, status, parseInstant(from), parseInstant(to));
        return PageResponse.of(reservationService.search(criteria, pageable), ReservationResponse::from);
    }

    @PostMapping("/{id}/cancel")
    public ReservationResponse cancel(
            @PathVariable long id,
            @RequestBody(required = false) CancelReservationRequest request,
            Authentication authentication) {
        String reason = request == null ? null : request.reason();
        return ReservationResponse.from(
                reservationService.cancel(id, userId(authentication), privileged(authentication), reason));
    }

    @PatchMapping("/{id}/no-show")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public ReservationResponse markNoShow(@PathVariable long id) {
        return ReservationResponse.from(reservationService.markNoShow(id));
    }

    @PostMapping("/{id}/participants")
    public ReservationResponse addParticipant(
            @PathVariable long id,
            @Valid @RequestBody AddParticipantRequest request,
            Authentication authentication) {
        return ReservationResponse.from(
                reservationService.addParticipant(id, userId(authentication), request.name()));
    }

    private static Instant parseInstant(String value) {
        return value == null || value.isBlank() ? null : Instant.parse(value);
    }

    private static UUID userId(Authentication authentication) {
        return UUID.fromString(authentication.getName());
    }

    private static boolean privileged(Authentication authentication) {
        for (GrantedAuthority authority : authentication.getAuthorities()) {
            String role = authority.getAuthority();
            if (role.equals("ROLE_LIBRARIAN") || role.equals("ROLE_ADMIN")) {
                return true;
            }
        }
        return false;
    }
}
