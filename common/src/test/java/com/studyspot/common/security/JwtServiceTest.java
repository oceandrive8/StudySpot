
package com.studyspot.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-0123456789-abcdefghij";
    private static final JwtProperties PROPS =
            new JwtProperties(SECRET, Duration.ofHours(1), "studyspot");

    private static final UUID USER_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000001");

    private final JwtService service = new JwtService(PROPS);

    @Test
    void issuedTokenIsValidAndCarriesUserIdEmailAndRoles() {
        IssuedToken token = service.issue(USER_ID, "student1@studyspot.local", List.of("STUDENT"));

        Jwt jwt = service.decode(token.value());

        assertThat(jwt.getSubject()).isEqualTo(USER_ID.toString());
        assertThat(jwt.getClaimAsString(JwtClaimNames.EMAIL)).isEqualTo("student1@studyspot.local");
        assertThat(jwt.getClaimAsStringList(JwtClaimNames.ROLES)).containsExactly("STUDENT");
        assertThat(jwt.getHeaders()).containsEntry("alg", "HS256");
        assertThat(jwt.getExpiresAt()).isEqualTo(token.expiresAt().truncatedTo(ChronoUnit.SECONDS));
    }

    @Test
    void tamperedSignatureIsRejected() {
        String token = service.issue(USER_ID, "a@b.c", List.of("STUDENT")).value();
        String[] parts = token.split("\\.");
        char first = parts[2].charAt(0);
        parts[2] = (first == 'A' ? 'B' : 'A') + parts[2].substring(1);
        String tampered = String.join(".", parts);

        assertThatThrownBy(() -> service.decode(tampered))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        JwtService other = new JwtService(
                new JwtProperties("another-secret-0123456789-abcdefghijkl",
                        Duration.ofHours(1), "studyspot"));

        String foreign = other.issue(USER_ID, "a@b.c", List.of("ADMIN")).value();

        assertThatThrownBy(() -> service.decode(foreign))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void expiredTokenIsRejected() {
        Clock threeHoursAgo = Clock.fixed(
                Instant.now().minus(Duration.ofHours(3)), ZoneOffset.UTC);

        String old = new JwtService(PROPS, threeHoursAgo)
                .issue(USER_ID, "a@b.c", List.of("STUDENT")).value();

        assertThatThrownBy(() -> service.decode(old))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void tokenFromAnotherIssuerIsRejected() {
        JwtService otherIssuer = new JwtService(
                new JwtProperties(SECRET, Duration.ofHours(1), "somebody-else"));

        String token = otherIssuer.issue(USER_ID, "a@b.c", List.of("STUDENT")).value();

        assertThatThrownBy(() -> service.decode(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void garbageIsRejected() {
        assertThatThrownBy(() -> service.decode("not-a-jwt"))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void missingOrShortSecretFailsAtStartup() {
        assertThatThrownBy(() -> new JwtProperties(null, Duration.ofHours(1), "studyspot"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");

        assertThatThrownBy(() -> new JwtProperties("too-short", Duration.ofHours(1), "studyspot"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 bytes");
    }
}
