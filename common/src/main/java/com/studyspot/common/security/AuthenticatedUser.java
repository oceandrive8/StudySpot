
package com.studyspot.common.security;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.security.oauth2.jwt.Jwt;

// Текущий пользователь из JWT. id для проверок доступа берите только отсюда, не из тела запроса и не из X-User-Id.
public record AuthenticatedUser(UUID id, String email, Set<String> roles) {

    public static AuthenticatedUser from(Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList(JwtClaimNames.ROLES);

        return new AuthenticatedUser(
                UUID.fromString(jwt.getSubject()),
                jwt.getClaimAsString(JwtClaimNames.EMAIL),
                roles == null ? Set.of() : Set.copyOf(roles));
    }

    public boolean hasRole(String role) {
        return roles.contains(role);
    }

    static Set<String> roleNames(Collection<String> authorities) {
        return authorities.stream()
                .filter(a -> a.startsWith(Roles.ROLE_PREFIX))
                .map(a -> a.substring(Roles.ROLE_PREFIX.length()))
                .collect(Collectors.toUnmodifiableSet());
    }
}
