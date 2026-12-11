package com.studyspot.identity.web.dto;

import java.time.Instant;

public record TokenResponse(String accessToken, String tokenType, long expiresIn, Instant expiresAt,
                            UserResponse user) {
}
