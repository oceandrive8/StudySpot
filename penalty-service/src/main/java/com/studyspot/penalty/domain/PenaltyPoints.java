package com.studyspot.penalty.domain;


public record PenaltyPoints(int value) {

    public static final PenaltyPoints ZERO = new PenaltyPoints(0);

    public PenaltyPoints {
        if (value < 0) {
            throw new IllegalArgumentException("Penalty points cannot be negative: " + value);
        }
    }

    public static PenaltyPoints of(int value) {
        return new PenaltyPoints(value);
    }

    public PenaltyPoints plus(PenaltyPoints other) {
        return new PenaltyPoints(value + other.value);
    }

    public boolean isAtLeast(PenaltyPoints other) {
        return value >= other.value;
    }
}