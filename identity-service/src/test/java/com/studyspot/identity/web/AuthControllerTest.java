
package com.studyspot.identity.web;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.security.autoconfigure.SecurityAutoConfiguration;

import com.studyspot.common.security.IssuedToken;
import com.studyspot.common.security.StudySpotSecurityAutoConfiguration;
import com.studyspot.identity.application.AuthService;
import com.studyspot.identity.config.SecurityConfig;
import com.studyspot.identity.domain.AccountDeactivatedException;
import com.studyspot.identity.domain.EmailAlreadyUsedException;
import com.studyspot.identity.domain.InvalidCredentialsException;
import com.studyspot.identity.domain.Role;
import com.studyspot.identity.domain.User;
import com.studyspot.identity.web.mapper.UserMapper;

@WebMvcTest(AuthController.class)
@ImportAutoConfiguration({
        SecurityAutoConfiguration.class,
        StudySpotSecurityAutoConfiguration.class
})
@Import({SecurityConfig.class, UserMapper.class})
@ActiveProfiles("test")
class AuthControllerTest {

    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

    private static final UUID STUDENT_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private AuthService authService;

    private static User student(UUID id) {
        return User.restore(
                id,
                "new@studyspot.local",
                "New Student",
                "$2a$hash",
                true,
                Set.of(Role.STUDENT),
                NOW);
    }

    @Test
    void registerIsPublicAndReturns201WithLocation() throws Exception {
        UUID registeredId =
                UUID.fromString("00000000-0000-0000-0000-000000000101");

        when(authService.register("new@studyspot.local", "New Student", "Secret123"))
                .thenReturn(student(registeredId));

        mvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"new@studyspot.local","fullName":"New Student","password":"Secret123"}"""))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/users/" + registeredId))
                .andExpect(jsonPath("$.id").value(registeredId.toString()))
                .andExpect(jsonPath("$.roles[0]").value("STUDENT"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void registerWithInvalidBodyReturns400() throws Exception {
        mvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"not-an-email","fullName":"","password":""}"""))
                .andExpect(status().isBadRequest());
    }

    @Test
    void registerWithTakenEmailReturns409() throws Exception {
        when(authService.register(anyString(), anyString(), anyString()))
                .thenThrow(new EmailAlreadyUsedException("student1@studyspot.local"));

        mvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"student1@studyspot.local","fullName":"Copy","password":"Secret123"}"""))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void loginReturnsBearerToken() throws Exception {
        Instant expires = Instant.now().plusSeconds(3600);

        when(authService.login("student1@studyspot.local", "Student123"))
                .thenReturn(new AuthService.LoginResult(
                        new IssuedToken("header.payload.sig", expires),
                        student(STUDENT_ID)));

        mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"student1@studyspot.local","password":"Student123"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("header.payload.sig"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"));
    }

    @Test
    void loginWithWrongPasswordReturns401() throws Exception {
        when(authService.login(eq("student1@studyspot.local"), anyString()))
                .thenThrow(new InvalidCredentialsException());

        mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"student1@studyspot.local","password":"Wrong1234"}"""))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid email or password"));
    }

    @Test
    void loginOfDeactivatedAccountReturns403() throws Exception {
        when(authService.login(anyString(), anyString()))
                .thenThrow(new AccountDeactivatedException());

        mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"gone@studyspot.local","password":"Student123"}"""))
                .andExpect(status().isForbidden());
    }
}
