package com.studyspot.identity.domain;

public final class PasswordPolicy {
    public static final int MIN_LENGTH = 8;
    public static final int MAX_LENGTH = 72;

    private PasswordPolicy() {
    }

    public static void validate(String rawPassword) {
        if (rawPassword == null || rawPassword.isBlank()) {
            throw new WeakPasswordException("Password is required");
        }
        if (rawPassword.length() < MIN_LENGTH) {
            throw new WeakPasswordException("Password must have at least " + MIN_LENGTH + " characters");
        }
        if (rawPassword.length() > MAX_LENGTH) {
            throw new WeakPasswordException("Password must have at most " + MAX_LENGTH + " characters");
        }
        if (rawPassword.chars().noneMatch(Character::isDigit)) {
            throw new WeakPasswordException("Password must contain at least one digit");
        }
        if (rawPassword.chars().noneMatch(Character::isLetter)) {
            throw new WeakPasswordException("Password must contain at least one letter");
        }
    }
}
