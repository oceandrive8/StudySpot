
package com.studyspot.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.util.ReflectionTestUtils;

import com.studyspot.common.security.JwtClaimNames;
import com.studyspot.common.security.JwtProperties;
import com.studyspot.common.security.JwtService;
import com.studyspot.identity.domain.AccountDeactivatedException;
import com.studyspot.identity.domain.EmailAlreadyUsedException;
import com.studyspot.identity.domain.InvalidCredentialsException;
import com.studyspot.identity.domain.Role;
import com.studyspot.identity.domain.User;
import com.studyspot.identity.domain.WeakPasswordException;
import com.studyspot.identity.persistence.UserEntity;
import com.studyspot.identity.persistence.UserRepository;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final Instant NOW = Instant.now();

    private static final UUID LIBRARIAN_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000002");

    private static final UUID STUDENT_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000001");

    private static final UUID DEACTIVATED_USER_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000009");

    @Mock
    private UserRepository users;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);

    private final JwtService jwtService = new JwtService(
            new JwtProperties(
                    "unit-test-secret-0123456789-abcdefghij",
                    Duration.ofHours(1),
                    "studyspot"));

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(
                users,
                encoder,
                jwtService,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private UserEntity storedUser(
            UUID id,
            String email,
            String rawPassword,
            boolean active,
            Role role) {

        User user = User.restore(
                null,
                email,
                "Some Name",
                encoder.encode(rawPassword),
                active,
                Set.of(role),
                NOW);

        UserEntity entity = UserEntity.fromNewUser(user);
        ReflectionTestUtils.setField(entity, "id", id);

        return entity;
    }

    @Test
    void registerCreatesStudentWithHashedPasswordAndNormalizedEmail() {
        when(users.existsByEmail("new@studyspot.local")).thenReturn(false);
        when(users.saveAndFlush(any(UserEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        User user = authService.register(
                " NEW@studyspot.local ",
                "New Student",
                "Secret123");

        assertThat(user.getRoles()).containsExactly(Role.STUDENT);
        assertThat(user.getEmail()).isEqualTo("new@studyspot.local");
        assertThat(user.getPasswordHash()).isNotEqualTo("Secret123");
        assertThat(encoder.matches("Secret123", user.getPasswordHash())).isTrue();
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(users.existsByEmail("student1@studyspot.local")).thenReturn(true);

        assertThatThrownBy(() ->
                authService.register(
                        "student1@studyspot.local",
                        "X",
                        "Secret123"))
                .isInstanceOf(EmailAlreadyUsedException.class);

        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void registerTurnsUniqueConstraintRaceIntoConflict() {
        when(users.existsByEmail("race@studyspot.local")).thenReturn(false);
        when(users.saveAndFlush(any(UserEntity.class)))
                .thenThrow(new DataIntegrityViolationException("uk_users_email"));

        assertThatThrownBy(() ->
                authService.register(
                        "race@studyspot.local",
                        "X",
                        "Secret123"))
                .isInstanceOf(EmailAlreadyUsedException.class);
    }

    @Test
    void registerRejectsWeakPasswordBeforeTouchingTheDatabase() {
        assertThatThrownBy(() ->
                authService.register(
                        "weak@studyspot.local",
                        "X",
                        "password"))
                .isInstanceOf(WeakPasswordException.class);

        verify(users, never()).existsByEmail(any());
    }

    @Test
    void loginReturnsTokenWithUserIdAndRoles() {
        when(users.findByEmail("librarian1@studyspot.local"))
                .thenReturn(Optional.of(
                        storedUser(
                                LIBRARIAN_ID,
                                "librarian1@studyspot.local",
                                "Librarian123",
                                true,
                                Role.LIBRARIAN)));

        AuthService.LoginResult result = authService.login(
                "Librarian1@studyspot.local",
                "Librarian123");

        Jwt jwt = jwtService.decode(result.token().value());

        assertThat(jwt.getSubject()).isEqualTo(LIBRARIAN_ID.toString());
        assertThat(jwt.getClaimAsStringList(JwtClaimNames.ROLES))
                .containsExactly("LIBRARIAN");
    }

    @Test
    void loginWithWrongPasswordFails() {
        when(users.findByEmail("student1@studyspot.local"))
                .thenReturn(Optional.of(
                        storedUser(
                                STUDENT_ID,
                                "student1@studyspot.local",
                                "Student123",
                                true,
                                Role.STUDENT)));

        assertThatThrownBy(() ->
                authService.login(
                        "student1@studyspot.local",
                        "Wrong1234"))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void loginWithUnknownEmailFailsWithSameError() {
        when(users.findByEmail("ghost@studyspot.local"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                authService.login(
                        "ghost@studyspot.local",
                        "Whatever1"))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Invalid email or password");
    }

    @Test
    void deactivatedUserCannotLogIn() {
        when(users.findByEmail("gone@studyspot.local"))
                .thenReturn(Optional.of(
                        storedUser(
                                DEACTIVATED_USER_ID,
                                "gone@studyspot.local",
                                "Student123",
                                false,
                                Role.STUDENT)));

        assertThatThrownBy(() ->
                authService.login(
                        "gone@studyspot.local",
                        "Student123"))
                .isInstanceOf(AccountDeactivatedException.class);
    }
}
