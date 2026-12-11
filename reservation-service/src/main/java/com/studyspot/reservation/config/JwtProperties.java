package com.studyspot.reservation.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "studyspot.jwt")
public record JwtProperties(String secret) {

    public JwtProperties {
        if (secret == null || secret.length() < 32) {
            throw new IllegalStateException("JWT_SECRET is missing or shorter than 32 characters");
        }
    }
}
