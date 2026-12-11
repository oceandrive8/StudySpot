package com.studyspot.identity.web.mapper;

import java.time.Duration;
import java.time.Instant;

import org.springframework.stereotype.Component;

import com.studyspot.identity.application.AuthService.LoginResult;
import com.studyspot.identity.domain.User;
import com.studyspot.identity.web.dto.TokenResponse;
import com.studyspot.identity.web.dto.UserResponse;

@Component
public class UserMapper {
    public UserResponse toResponse(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getFullName(),
                user.getRoles(), user.isActive(), user.getCreatedAt());
    }

    public TokenResponse toTokenResponse(LoginResult result, Instant now) {
        long expiresIn = Math.max(0, Duration.between(now, result.token().expiresAt()).toSeconds());
        return new TokenResponse(result.token().value(), "Bearer", expiresIn,
                result.token().expiresAt(), toResponse(result.user()));
    }
}
