package com.studyspot.penalty.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class PenaltyPointsTest {

    @Test
    void negativeValueIsRejected() {
        assertThatThrownBy(() -> PenaltyPoints.of(-1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void plusAddsValues() {
        assertThat(PenaltyPoints.of(1).plus(PenaltyPoints.of(2))).isEqualTo(PenaltyPoints.of(3));
    }

    @Test
    void isAtLeastComparesWithThreshold() {
        assertThat(PenaltyPoints.of(3).isAtLeast(PenaltyPoints.of(3))).isTrue();
        assertThat(PenaltyPoints.of(2).isAtLeast(PenaltyPoints.of(3))).isFalse();
    }
}