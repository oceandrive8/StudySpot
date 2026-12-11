package com.studyspot.identity.persistence;

import java.time.Instant;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import org.hibernate.annotations.BatchSize;

import com.studyspot.identity.domain.Role;
import com.studyspot.identity.domain.User;

@Entity
@Table(name = "users")
public class UserEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    // The roles of a page of users load with one extra query, no N+1.
    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 50)
    private Set<UserRoleEntity> roles = new HashSet<>();

    protected UserEntity() {
    }

    public static UserEntity fromNewUser(User user) {
        UserEntity entity = new UserEntity();
        entity.email = user.getEmail();
        entity.fullName = user.getFullName();
        entity.passwordHash = user.getPasswordHash();
        entity.active = user.isActive();
        entity.createdAt = user.getCreatedAt();
        user.getRoles().forEach(entity::addRole);
        return entity;
    }

    public void applyChanges(User user) {
        this.active = user.isActive();
        Set<Role> wanted = user.getRoles();

        // Remove only the roles that are gone and add only the new ones: Hibernate runs
        // inserts before deletes, so an identical (user_id, role) pair would break uniqueness.
        roles.removeIf(r -> !wanted.contains(r.getRole()));
        Set<Role> current = currentRoles();
        wanted.stream().filter(r -> !current.contains(r)).forEach(this::addRole);
    }

    public User toDomain() {
        return User.restore(id, email, fullName, passwordHash, active, currentRoles(), createdAt);
    }

    private void addRole(Role role) {
        roles.add(new UserRoleEntity(this, role));
    }

    private Set<Role> currentRoles() {
        Set<Role> result = EnumSet.noneOf(Role.class);
        result.addAll(roles.stream().map(UserRoleEntity::getRole).collect(Collectors.toSet()));
        return result;
    }

    public UUID getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }
}
