
package com.studyspot.common.security;

import java.util.Set;
import java.util.UUID;

import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

// Бин @authz для правила владения, пример: @PreAuthorize("@authz.isOwnerOrStaff(authentication, #userId)")
public class AuthorizationRules {

    private final RoleHierarchy roleHierarchy;

    public AuthorizationRules(RoleHierarchy roleHierarchy) {
        this.roleHierarchy = roleHierarchy;
    }

    public boolean isSelf(Authentication authentication, UUID userId) {
        if (!isLoggedIn(authentication) || userId == null) {
            return false;
        }

        return userId.toString().equals(authentication.getName());
    }

    public boolean isStaff(Authentication authentication) {
        return hasRole(authentication, Roles.LIBRARIAN);
    }

    public boolean isAdmin(Authentication authentication) {
        return hasRole(authentication, Roles.ADMIN);
    }

    public boolean isOwnerOrStaff(Authentication authentication, UUID ownerId) {
        return isSelf(authentication, ownerId) || isStaff(authentication);
    }

    public boolean hasRole(Authentication authentication, String role) {
        if (!isLoggedIn(authentication)) {
            return false;
        }

        Set<String> reachable = AuthenticatedUser.roleNames(
                roleHierarchy.getReachableGrantedAuthorities(authentication.getAuthorities()).stream()
                        .map(GrantedAuthority::getAuthority)
                        .toList());

        return reachable.contains(role);
    }

    private static boolean isLoggedIn(Authentication authentication) {
        return authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }
}
