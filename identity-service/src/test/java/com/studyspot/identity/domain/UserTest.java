package com.studyspot.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class UserTest {

    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000005");
    private static final UUID ADMIN_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");

    private static User stored(UUID id, boolean active, Role... roles) {
        return User.restore(
                id,
                "user" + id + "@studyspot.local",
                "User " + id,
                "$2a$hash",
                active,
                Set.of(roles),
                NOW
        );
    }

    @Test
    void selfRegisteredUserIsAlwaysStudentAndActive() {
        User user = User.registerStudent(
                "  New.Student@Example.COM ",
                "New Student",
                "$2a$hash",
                NOW
        );

        assertThat(user.getRoles()).containsExactly(Role.STUDENT);
        assertThat(user.isActive()).isTrue();
        assertThat(user.getEmail()).isEqualTo("new.student@example.com");
    }

    @Test
    void deactivatedUserCannotLogIn() {
        User user = stored(USER_ID, true, Role.STUDENT);
        user.deactivate(ADMIN_ID);

        assertThatThrownBy(user::ensureCanLogIn)
                .isInstanceOf(AccountDeactivatedException.class);
    }

    @Test
    void activeUserCanLogIn() {
        assertThatCode(() -> stored(USER_ID, true, Role.STUDENT).ensureCanLogIn())
                .doesNotThrowAnyException();
    }

    @Test
    void adminCanGrantRoles() {
        User user = stored(USER_ID, true, Role.STUDENT);
        user.changeRoles(Set.of(Role.LIBRARIAN), ADMIN_ID);

        assertThat(user.getRoles()).containsExactly(Role.LIBRARIAN);
    }

    @Test
    void userMustKeepAtLeastOneRole() {
        User user = stored(USER_ID, true, Role.STUDENT);

        assertThatThrownBy(() -> user.changeRoles(Set.of(), ADMIN_ID))
                .isInstanceOf(InvalidRoleChangeException.class);
    }

    @Test
    void adminCannotRemoveOwnAdminRole() {
        User admin = stored(ADMIN_ID, true, Role.ADMIN);

        assertThatThrownBy(() -> admin.changeRoles(Set.of(Role.LIBRARIAN), ADMIN_ID))
                .isInstanceOf(InvalidRoleChangeException.class);
    }

    @Test
    void adminCannotDeactivateThemselves() {
        User admin = stored(ADMIN_ID, true, Role.ADMIN);

        assertThatThrownBy(() -> admin.deactivate(ADMIN_ID))
                .isInstanceOf(InvalidRoleChangeException.class);

        assertThat(admin.isActive()).isTrue();
    }
}
