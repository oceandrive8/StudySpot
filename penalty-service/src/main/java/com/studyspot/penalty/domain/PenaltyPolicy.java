package com.studyspot.penalty.domain;

import java.time.Duration;

public final class PenaltyPolicy {

    /** A point stays active for 30 days. */
    public static final Duration POINT_VALIDITY = Duration.ofDays(30);

    /** Reaching this many active points blocks the account. */
    public static final PenaltyPoints BLOCK_THRESHOLD = PenaltyPoints.of(3);

    /** A block lasts 7 days. */
    public static final Duration BLOCK_DURATION = Duration.ofDays(7);

    private PenaltyPolicy() {
    }
}