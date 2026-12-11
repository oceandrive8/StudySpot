package com.studyspot.reservation.web;

import com.studyspot.reservation.application.ReservationService;
import com.studyspot.reservation.web.dto.CancelReservationRequest;
import com.studyspot.reservation.web.dto.CreateReservationRequest;
import com.studyspot.reservation.web.dto.ReservationResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping("/api/v1/reservations")
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(
            ReservationService reservationService
    ) {
        this.reservationService = reservationService;
    }

    @PostMapping
    public ResponseEntity<ReservationResponse> create(
            @Valid @RequestBody CreateReservationRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        ReservationResponse response =
                reservationService.create(request, jwt);

        return ResponseEntity
                .created(URI.create(
                        "/api/v1/reservations/" + response.id()
                ))
                .body(response);
    }

    @GetMapping("/my")
    public List<ReservationResponse> findMine(
            @AuthenticationPrincipal Jwt jwt
    ) {
        return reservationService.findMine(jwt);
    }

    @GetMapping("/{id:\\d+}")
    public ReservationResponse findById(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return reservationService.findMineById(id, jwt);
    }


    @PatchMapping("/{id}/cancel")
    public ResponseEntity<Void> cancel(
            @PathVariable Long id,
            @Valid @RequestBody(required = false)
            CancelReservationRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        String reason = request == null ? null : request.reason();

        reservationService.cancel(id, reason, jwt);

        return ResponseEntity.noContent().build();
    }
    @GetMapping
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public List<ReservationResponse> findAll(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return reservationService.findAll(page, size);
    }
}
