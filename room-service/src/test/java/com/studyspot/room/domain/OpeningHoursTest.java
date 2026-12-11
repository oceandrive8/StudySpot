package com.studyspot.room.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.studyspot.common.error.BusinessRuleException;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class OpeningHoursTest {

    @Test
    void acceptsOpenBeforeClose() {
        OpeningHours hours = new OpeningHours(LocalTime.of(8, 0), LocalTime.of(22, 0));
        assertThat(hours.openFrom()).isEqualTo(LocalTime.of(8, 0));
    }

    @Test
    void rejectsCloseBeforeOpen() {
        assertThatThrownBy(() -> new OpeningHours(LocalTime.of(18, 0), LocalTime.of(9, 0)))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("must be before");
    }

    @Test
    void rejectsEqualTimes() {
        assertThatThrownBy(() -> new OpeningHours(LocalTime.NOON, LocalTime.NOON))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void rejectsMissingTime() {
        assertThatThrownBy(() -> new OpeningHours(null, LocalTime.NOON))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void coversOnlyRangesInsideTheWindow() {
        OpeningHours hours = new OpeningHours(LocalTime.of(8, 0), LocalTime.of(20, 0));
        assertThat(hours.covers(LocalTime.of(8, 0), LocalTime.of(10, 0))).isTrue();
        assertThat(hours.covers(LocalTime.of(19, 0), LocalTime.of(20, 0))).isTrue();
        assertThat(hours.covers(LocalTime.of(7, 30), LocalTime.of(9, 0))).isFalse();
        assertThat(hours.covers(LocalTime.of(19, 30), LocalTime.of(20, 30))).isFalse();
    }
}
