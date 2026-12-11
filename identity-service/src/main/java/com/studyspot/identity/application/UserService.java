package com.studyspot.identity.application;

import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.studyspot.identity.domain.Role;
import com.studyspot.identity.domain.User;
import com.studyspot.identity.domain.UserNotFoundException;
import com.studyspot.identity.persistence.UserEntity;
import com.studyspot.identity.persistence.UserRepository;
import com.studyspot.identity.persistence.UserSpecifications;

@Service
public class UserService {
    private final UserRepository users;

    public UserService(UserRepository users) {
        this.users = users;
    }

    @Transactional(readOnly = true)
    public User get(UUID id) {
        return load(id).toDomain();
    }

    @Transactional(readOnly = true)
    public Page<User> search(Role role, String emailPart, Boolean active, Pageable pageable) {
        return users.findAll(UserSpecifications.matching(role, emailPart, active), pageable)
                .map(UserEntity::toDomain);
    }

    @Transactional
    public User changeRoles(UUID userId, Set<Role> roles, UUID actorId) {
        UserEntity entity = load(userId);
        User user = entity.toDomain();
        user.changeRoles(roles, actorId);
        entity.applyChanges(user);
        return user;
    }

    @Transactional
    public User deactivate(UUID userId, UUID actorId) {
        UserEntity entity = load(userId);
        User user = entity.toDomain();
        user.deactivate(actorId);
        entity.applyChanges(user);
        return user;
    }

    private UserEntity load(UUID id) {
        return users.findById(id).orElseThrow(() -> new UserNotFoundException(id));
    }
}