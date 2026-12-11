package com.studyspot.identity.domain;

import java.time.Instant;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public class User {
    private final UUID id;
    private final String email;
    private final String fullName;
    private final String passwordHash;
    private final Instant createdAt;
    private final EnumSet<Role> roles;
    private boolean active;

    private User(UUID id, String email, String fullName, String passwordHash,
                 boolean active, Set<Role> roles, Instant createdAt) {
        this.id = id;
        this.email = normalizeEmail(email);
        this.fullName = requireText(fullName, "Full name").trim();
        this.passwordHash = requireText(passwordHash, "Password hash");
        this.active = active;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        if (roles == null || roles.isEmpty()) {
            throw new InvalidRoleChangeException("A user must have at least one role");
        }
        this.roles = EnumSet.copyOf(roles);
    }

    // Self-registration always creates a STUDENT. The id is null until the DB assigns it.
    public static User registerStudent(String email, String fullName, String passwordHash, Instant now) {
        return new User(null, email, fullName, passwordHash, true, EnumSet.of(Role.STUDENT), now);
    }

    public static User restore(UUID id, String email, String fullName, String passwordHash,
                               boolean active, Set<Role> roles, Instant createdAt) {
        return new User(id, email, fullName, passwordHash, active, roles, createdAt);
    }

    public static String normalizeEmail(String email) {
        return requireText(email, "Email").trim().toLowerCase(Locale.ROOT);
    }

    public void ensureCanLogIn() {
        if (!active) {
            throw new AccountDeactivatedException();
        }
    }

    // An admin cannot remove their own ADMIN role, or the system could end up with no admins.
    public void changeRoles(Set<Role> newRoles, UUID actorId) {
        if (newRoles == null || newRoles.isEmpty()) {
            throw new InvalidRoleChangeException("A user must have at least one role");
        }
        if (isSameUser(actorId) && roles.contains(Role.ADMIN) && !newRoles.contains(Role.ADMIN)) {
            throw new InvalidRoleChangeException("You cannot remove your own ADMIN role");
        }
        roles.clear();
        roles.addAll(newRoles);
    }

    public void deactivate(UUID actorId) {
        if (isSameUser(actorId)) {
            throw new InvalidRoleChangeException("You cannot deactivate your own account");
        }
        active = false;
    }

    private boolean isSameUser(UUID actorId) {
        return id != null && id.equals(actorId);
    }

    private static String requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " is required");
        }
        return value;
    }

    public UUID getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getFullName() {
        return fullName;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public boolean isActive() {
        return active;
    }

    public Set<Role> getRoles() {
        return Collections.unmodifiableSet(roles);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
