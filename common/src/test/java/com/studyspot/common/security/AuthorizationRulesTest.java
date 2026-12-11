
package com.studyspot.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;

class AuthorizationRulesTest {

    private static final UUID STUDENT_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000001");

    private static final UUID OTHER_USER_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000002");

    private static final UUID LIBRARIAN_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000003");

    private static final UUID ADMIN_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000004");

    private final AuthorizationRules authz =
            new AuthorizationRules(StudySpotSecurityAutoConfiguration.roleHierarchy());

    private static Authentication user(UUID id, String role) {
        return new TestingAuthenticationToken(
                id.toString(),
                null,
                "ROLE_" + role);
    }

    @Test
    void studentIsOwnerOfOwnDataOnly() {
        Authentication student = user(STUDENT_ID, Roles.STUDENT);

        assertThat(authz.isOwnerOrStaff(student, STUDENT_ID)).isTrue();
        assertThat(authz.isOwnerOrStaff(student, OTHER_USER_ID)).isFalse();
        assertThat(authz.isStaff(student)).isFalse();
    }

    @Test
    void librarianAndAdminAreStaff() {
        assertThat(authz.isOwnerOrStaff(
                user(LIBRARIAN_ID, Roles.LIBRARIAN),
                STUDENT_ID)).isTrue();

        assertThat(authz.isOwnerOrStaff(
                user(ADMIN_ID, Roles.ADMIN),
                STUDENT_ID)).isTrue();
    }

    @Test
    void hierarchyAdminAboveLibrarianAboveStudent() {
        assertThat(authz.hasRole(
                user(ADMIN_ID, Roles.ADMIN),
                Roles.STUDENT)).isTrue();

        assertThat(authz.hasRole(
                user(LIBRARIAN_ID, Roles.LIBRARIAN),
                Roles.STUDENT)).isTrue();

        assertThat(authz.isAdmin(
                user(LIBRARIAN_ID, Roles.LIBRARIAN))).isFalse();
    }

    @Test
    void anonymousGetsNothing() {
        assertThat(authz.isOwnerOrStaff(null, STUDENT_ID)).isFalse();
        assertThat(authz.isSelf(
                user(STUDENT_ID, Roles.STUDENT),
                null)).isFalse();
    }
}
