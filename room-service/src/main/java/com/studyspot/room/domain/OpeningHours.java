package com.studyspot.room.domain;

import com.studyspot.common.error.BusinessRuleException;
import java.time.LocalTime;

/**
 * Value object: the daily time window in which a room can be used.
 * Rule: both times are set and the room opens before it closes.
 */
public record OpeningHours(LocalTime openFrom, LocalTime openTo) {

    public OpeningHours {
        if (openFrom == null || openTo == null) {
            throw new BusinessRuleException("Opening hours must have both openFrom and openTo");
        }
        if (!openFrom.isBefore(openTo)) {
            throw new BusinessRuleException("Opening hours are invalid: openFrom (" + openFrom
                    + ") must be before openTo (" + openTo + ")");
        }
    }

    /** True when [start, end) lies inside the opening hours. Useful for reservation checks. */
    public boolean covers(LocalTime start, LocalTime end) {
        return !start.isBefore(openFrom) && !end.isAfter(openTo) && start.isBefore(end);
    }
}
