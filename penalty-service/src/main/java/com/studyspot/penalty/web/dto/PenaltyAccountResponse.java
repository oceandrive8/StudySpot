package com.studyspot.penalty.web.dto;

import java.time.Instant;
import java.util.UUID;

public record PenaltyAccountResponse(
        UUID userId,
        int activePoints,
        boolean blocked,
        Instant blockedUntil
) {}