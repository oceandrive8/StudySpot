package com.studyspot.penalty.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** studyspot.jwt.secret = the shared HS256 key (from the JWT_SECRET environment variable). */
@ConfigurationProperties(prefix = "studyspot.jwt")
public record JwtProperties(String secret) {

    public JwtProperties {
        if (secret == null || secret.length() < 32) {
            throw new IllegalStateException(
                    "JWT_SECRET is missing or shorter than 32 characters (set it in .env or the run configuration)");
        }
    }
}