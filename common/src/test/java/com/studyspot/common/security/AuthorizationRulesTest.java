package com.studyspot.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;

class AuthorizationRulesTest {
    private final AuthorizationRules authz =
            new AuthorizationRules(StudySpotSecurityAutoConfiguration.roleHierarchy());

    private static Authentication user(long id, String role) {
        return new TestingAuthenticationToken(Long.toString(id), null, "ROLE_" + role);
    }

    @Test
    void studentIsOwnerOfOwnDataOnly() {
        Authentication student = user(1, Roles.STUDENT);

        assertThat(authz.isOwnerOrStaff(student, 1L)).isTrue();
        assertThat(authz.isOwnerOrStaff(student, 2L)).isFalse();
        assertThat(authz.isStaff(student)).isFalse();
    }

    @Test
    void librarianAndAdminAreStaff() {
        assertThat(authz.isOwnerOrStaff(user(2, Roles.LIBRARIAN), 1L)).isTrue();
        assertThat(authz.isOwnerOrStaff(user(3, Roles.ADMIN), 1L)).isTrue();
    }

    @Test
    void hierarchyAdminAboveLibrarianAboveStudent() {
        assertThat(authz.hasRole(user(3, Roles.ADMIN), Roles.STUDENT)).isTrue();
        assertThat(authz.hasRole(user(2, Roles.LIBRARIAN), Roles.STUDENT)).isTrue();
        assertThat(authz.isAdmin(user(2, Roles.LIBRARIAN))).isFalse();
    }

    @Test
    void anonymousGetsNothing() {
        assertThat(authz.isOwnerOrStaff(null, 1L)).isFalse();
        assertThat(authz.isSelf(user(1, Roles.STUDENT), null)).isFalse();
    }
}
