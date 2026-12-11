package com.studyspot.common.security;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "studyspot.jwt")
public record JwtProperties(
        String secret,
        @DefaultValue("PT1H") Duration ttl,
        @DefaultValue("studyspot") String issuer) {
    public static final int MIN_SECRET_BYTES = 32;

    public JwtProperties {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException(
                    "studyspot.jwt.secret is not set. Put JWT_SECRET in your .env file (see .env.example).");
        }
        if (secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "studyspot.jwt.secret must be at least " + MIN_SECRET_BYTES + " bytes for HS256.");
        }
        if (ttl == null || ttl.isNegative() || ttl.isZero()) {
            throw new IllegalStateException("studyspot.jwt.ttl must be positive.");
        }
    }
}
