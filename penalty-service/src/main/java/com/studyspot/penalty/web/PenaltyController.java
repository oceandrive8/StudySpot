package com.studyspot.penalty.web;

import com.studyspot.penalty.application.penalty.AccountSummary;
import com.studyspot.penalty.application.penalty.PenaltyQueryService;
import com.studyspot.penalty.application.penalty.RecordSearchCriteria;
import com.studyspot.penalty.application.penalty.RecordView;
import com.studyspot.penalty.domain.PenaltyReason;
import com.studyspot.penalty.web.dto.PenaltyAccountResponse;
import com.studyspot.penalty.web.dto.PenaltyRecordResponse;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/penalties")
public class PenaltyController {

    private final PenaltyQueryService penaltyQueryService;

    public PenaltyController(PenaltyQueryService penaltyQueryService) {
        this.penaltyQueryService = penaltyQueryService;
    }

    @GetMapping("/me")
    public PenaltyAccountResponse getMyAccount(
            @AuthenticationPrincipal Jwt jwt) {

        UUID userId = UUID.fromString(jwt.getSubject());

        return toResponse(penaltyQueryService.getAccount(userId));
    }

    @GetMapping("/accounts/{userId}")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public PenaltyAccountResponse getAccount(@PathVariable UUID userId) {
        return toResponse(penaltyQueryService.getAccount(userId));
    }

    @GetMapping("/records")
    @PreAuthorize("hasAnyRole('LIBRARIAN', 'ADMIN')")
    public Page<PenaltyRecordResponse> searchRecords(
            @RequestParam(required = false) UUID userId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) PenaltyReason reason,
            Pageable pageable) {

        if (from != null && to != null && !from.isBefore(to)) {
            throw new IllegalArgumentException(
                    "'from' must be earlier than 'to'"
            );
        }

        RecordSearchCriteria criteria =
                new RecordSearchCriteria(userId, from, to, reason);

        return penaltyQueryService.searchRecords(criteria, pageable)
                .map(this::toResponse);
    }

    @PostMapping("/accounts/{userId}/forgive")
    @PreAuthorize("hasRole('ADMIN')")
    public int forgive(@PathVariable UUID userId) {
        return penaltyQueryService.forgive(userId);
    }

    private PenaltyAccountResponse toResponse(AccountSummary summary) {
        return new PenaltyAccountResponse(
                summary.userId(),
                summary.activePoints(),
                summary.blocked(),
                summary.blockedUntil()
        );
    }

    private PenaltyRecordResponse toResponse(RecordView record) {
        return new PenaltyRecordResponse(
                record.id(),
                record.userId(),
                record.reservationId(),
                record.reason(),
                record.points(),
                record.createdAt(),
                record.expiresAt()
        );
    }
}

