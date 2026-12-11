package com.studyspot.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Set;

import org.junit.jupiter.api.Test;

class UserTest {
    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

    private static User stored(long id, boolean active, Role... roles) {
        return User.restore(id, "user" + id + "@studyspot.local", "User " + id, "$2a$hash", active, Set.of(roles), NOW);
    }

    @Test
    void selfRegisteredUserIsAlwaysStudentAndActive() {
        User user = User.registerStudent("  New.Student@Example.COM ", "New Student", "$2a$hash", NOW);

        assertThat(user.getRoles()).containsExactly(Role.STUDENT);
        assertThat(user.isActive()).isTrue();
        assertThat(user.getEmail()).isEqualTo("new.student@example.com");
    }

    @Test
    void deactivatedUserCannotLogIn() {
        User user = stored(5, true, Role.STUDENT);
        user.deactivate(3);

        assertThatThrownBy(user::ensureCanLogIn).isInstanceOf(AccountDeactivatedException.class);
    }

    @Test
    void activeUserCanLogIn() {
        assertThatCode(stored(5, true, Role.STUDENT)::ensureCanLogIn).doesNotThrowAnyException();
    }

    @Test
    void adminCanGrantRoles() {
        User user = stored(5, true, Role.STUDENT);
        user.changeRoles(Set.of(Role.LIBRARIAN), 3);

        assertThat(user.getRoles()).containsExactly(Role.LIBRARIAN);
    }

    @Test
    void userMustKeepAtLeastOneRole() {
        User user = stored(5, true, Role.STUDENT);

        assertThatThrownBy(() -> user.changeRoles(Set.of(), 3)).isInstanceOf(InvalidRoleChangeException.class);
    }

    @Test
    void adminCannotRemoveOwnAdminRole() {
        User admin = stored(3, true, Role.ADMIN);

        assertThatThrownBy(() -> admin.changeRoles(Set.of(Role.LIBRARIAN), 3))
                .isInstanceOf(InvalidRoleChangeException.class);
    }

    @Test
    void adminCannotDeactivateThemselves() {
        User admin = stored(3, true, Role.ADMIN);

        assertThatThrownBy(() -> admin.deactivate(3)).isInstanceOf(InvalidRoleChangeException.class);
        assertThat(admin.isActive()).isTrue();
    }
}
