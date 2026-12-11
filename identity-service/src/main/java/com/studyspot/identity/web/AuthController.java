package com.studyspot.identity.web;

import java.net.URI;
import java.time.Clock;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import com.studyspot.identity.application.AuthService;
import com.studyspot.identity.domain.User;
import com.studyspot.identity.web.dto.LoginRequest;
import com.studyspot.identity.web.dto.RegisterRequest;
import com.studyspot.identity.web.dto.TokenResponse;
import com.studyspot.identity.web.dto.UserResponse;
import com.studyspot.identity.web.mapper.UserMapper;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Auth", description = "Registration and login")
public class AuthController {
    private final AuthService authService;
    private final UserMapper mapper;
    private final Clock clock;

    public AuthController(AuthService authService, UserMapper mapper, Clock clock) {
        this.authService = authService;
        this.mapper = mapper;
        this.clock = clock;
    }

    @PostMapping("/register")
    @Operation(summary = "Register a student account (role is always STUDENT)")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        User user = authService.register(request.email(), request.fullName(), request.password());
        return ResponseEntity.created(URI.create("/api/v1/users/" + user.getId()))
                .body(mapper.toResponse(user));
    }

    @PostMapping("/login")
    @Operation(summary = "Log in and get a JWT access token")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return mapper.toTokenResponse(authService.login(request.email(), request.password()), clock.instant());
    }
}
