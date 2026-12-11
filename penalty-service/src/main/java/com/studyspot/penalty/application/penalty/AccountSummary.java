package com.studyspot.penalty.application.penalty;

import java.time.Instant;
import java.util.UUID;

public record AccountSummary(UUID userId, int activePoints, boolean blocked, Instant blockedUntil) { }