package com.studyspot.reservation.domain;

import com.studyspot.common.error.BusinessRuleException;
import java.time.Duration;
import java.time.Instant;

public record TimeRange(Instant start, Instant end) {

    public TimeRange {
        if (start == null || end == null) {
            throw new BusinessRuleException("Start and end time are required");
        }
        if (!end.isAfter(start)) {
            throw new BusinessRuleException("End time must be after start time");
        }
        Duration length = Duration.between(start, end);
        if (length.toMinutes() < 30) {
            throw new BusinessRuleException("A reservation must be at least 30 minutes long");
        }
        if (length.toMinutes() > 120) {
            throw new BusinessRuleException("A reservation must be at most 2 hours long");
        }
    }

    public boolean overlaps(TimeRange other) {
        return start.isBefore(other.end) && other.start.isBefore(end);
    }
}
