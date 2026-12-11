package com.studyspot.identity.persistence;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

import org.springframework.data.jpa.domain.Specification;

import com.studyspot.identity.domain.Role;

public final class UserSpecifications {
    private UserSpecifications() {
    }

    public static Specification<UserEntity> matching(Role role, String emailPart, Boolean active) {
        List<Specification<UserEntity>> filters = new ArrayList<>();
        if (role != null) {
            filters.add(hasRole(role));
        }
        if (emailPart != null && !emailPart.isBlank()) {
            filters.add(emailContains(emailPart));
        }
        if (active != null) {
            filters.add(isActive(active));
        }
        return Specification.allOf(filters);
    }

    // EXISTS вместо join: нет дублей строк, пагинация считает правильно.
    static Specification<UserEntity> hasRole(Role role) {
        return (root, query, cb) -> {
            Subquery<Long> sub = query.subquery(Long.class);
            Root<UserRoleEntity> userRole = sub.from(UserRoleEntity.class);
            sub.select(userRole.get("id"))
                    .where(cb.equal(userRole.get("user"), root), cb.equal(userRole.get("role"), role));
            return cb.exists(sub);
        };
    }

    static Specification<UserEntity> emailContains(String part) {
        String escaped = part.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return (root, query, cb) -> cb.like(root.get("email"), "%" + escaped + "%", '\\');
    }

    static Specification<UserEntity> isActive(boolean active) {
        return (root, query, cb) -> cb.equal(root.get("active"), active);
    }
}
