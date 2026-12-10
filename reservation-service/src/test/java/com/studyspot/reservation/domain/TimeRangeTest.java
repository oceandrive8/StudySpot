package com.studyspot.reservation.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.studyspot.common.error.BusinessRuleException;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class TimeRangeTest {

    private static final Instant TEN = Instant.parse("2026-12-12T10:00:00Z");

    private static TimeRange from10(int minutes) {
        return new TimeRange(TEN, TEN.plusSeconds(minutes * 60L));
    }

    @Test
    void validFrom30MinutesTo2Hours() {
        from10(30);
        from10(120);
    }

    @Test
    void endBeforeStartIsRejected() {
        assertThatThrownBy(() -> new TimeRange(TEN, TEN.minusSeconds(60)))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void tooShortIsRejected() {
        assertThatThrownBy(() -> from10(29)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void tooLongIsRejected() {
        assertThatThrownBy(() -> from10(121)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void overlap() {
        TimeRange tenToEleven = from10(60);
        TimeRange halfPastTen = new TimeRange(TEN.plusSeconds(1800), TEN.plusSeconds(5400));
        TimeRange elevenToTwelve = new TimeRange(TEN.plusSeconds(3600), TEN.plusSeconds(7200));

        assertThat(tenToEleven.overlaps(halfPastTen)).isTrue();
        assertThat(tenToEleven.overlaps(elevenToTwelve)).isFalse();
    }
}
