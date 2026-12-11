package com.studyspot.identity.web.dto;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import com.studyspot.identity.domain.Role;

public record UserResponse(
        UUID id,
        String email,
        String fullName,
        Set<Role> roles,
        boolean active,
        Instant createdAt
) {
}
