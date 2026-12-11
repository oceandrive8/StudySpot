package com.studyspot.identity.application;

import java.time.Clock;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.studyspot.common.security.IssuedToken;
import com.studyspot.common.security.JwtService;
import com.studyspot.identity.domain.EmailAlreadyUsedException;
import com.studyspot.identity.domain.InvalidCredentialsException;
import com.studyspot.identity.domain.PasswordPolicy;
import com.studyspot.identity.domain.Role;
import com.studyspot.identity.domain.User;
import com.studyspot.identity.persistence.UserEntity;
import com.studyspot.identity.persistence.UserRepository;

@Service
public class AuthService {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final Clock clock;

    // Для несуществующего email тоже считаем BCrypt, чтобы по времени ответа нельзя было узнать, зарегистрирован ли email.
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, JwtService jwtService, Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.clock = clock;
        this.dummyHash = passwordEncoder.encode("timing-equaliser-not-a-real-password-1");
    }

    @Transactional
    public User register(String email, String fullName, String rawPassword) {
        String normalizedEmail = User.normalizeEmail(email);
        PasswordPolicy.validate(rawPassword);
        if (users.existsByEmail(normalizedEmail)) {
            throw new EmailAlreadyUsedException(normalizedEmail);
        }

        User user = User.registerStudent(normalizedEmail, fullName, passwordEncoder.encode(rawPassword), clock.instant());
        try {
            // flush сразу: если две регистрации с одним email идут одновременно, вторая упадёт здесь на уникальном индексе.
            return users.saveAndFlush(UserEntity.fromNewUser(user)).toDomain();
        } catch (DataIntegrityViolationException e) {
            throw new EmailAlreadyUsedException(normalizedEmail);
        }
    }

    @Transactional(readOnly = true)
    public LoginResult login(String email, String rawPassword) {
        Optional<User> found = users.findByEmail(User.normalizeEmail(email)).map(UserEntity::toDomain);
        if (found.isEmpty()) {
            passwordEncoder.matches(rawPassword, dummyHash);
            throw new InvalidCredentialsException();
        }
        User user = found.get();
        if (!passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }
        user.ensureCanLogIn();

        IssuedToken token = jwtService.issue(
                user.getId(), user.getEmail(), user.getRoles().stream().map(Role::name).toList());
        return new LoginResult(token, user);
    }

    public record LoginResult(IssuedToken token, User user) {
    }
}
