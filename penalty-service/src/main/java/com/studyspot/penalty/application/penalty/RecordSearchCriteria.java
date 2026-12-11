package com.studyspot.penalty.application.penalty;

import com.studyspot.penalty.domain.PenaltyReason;
import java.time.Instant;
import java.util.UUID;

/** All fields optional. `from` is inclusive, `to` is exclusive. */
public record RecordSearchCriteria(UUID userId, Instant from, Instant to, PenaltyReason reason) { }