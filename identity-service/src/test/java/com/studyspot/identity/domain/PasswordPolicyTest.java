package com.studyspot.identity.domain;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class PasswordPolicyTest {
    @ParameterizedTest
    @ValueSource(strings = {"Student123", "abcdefg1", "1234567a"})
    void acceptsStrongPasswords(String password) {
        assertThatCode(() -> PasswordPolicy.validate(password)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "short1", "nodigitshere", "12345678"})
    void rejectsWeakPasswords(String password) {
        assertThatThrownBy(() -> PasswordPolicy.validate(password)).isInstanceOf(WeakPasswordException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {73, 100})
    void rejectsPasswordsLongerThanBcryptLimit(int length) {
        String tooLong = "a1".repeat(length);
        assertThatThrownBy(() -> PasswordPolicy.validate(tooLong)).isInstanceOf(WeakPasswordException.class);
    }
}
