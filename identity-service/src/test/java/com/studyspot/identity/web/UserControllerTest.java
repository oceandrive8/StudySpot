package com.studyspot.identity.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.security.autoconfigure.SecurityAutoConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.studyspot.common.security.JwtService;
import com.studyspot.common.security.StudySpotSecurityAutoConfiguration;
import com.studyspot.identity.application.UserService;
import com.studyspot.identity.config.SecurityConfig;
import com.studyspot.identity.domain.InvalidRoleChangeException;
import com.studyspot.identity.domain.Role;
import com.studyspot.identity.domain.User;
import com.studyspot.identity.web.mapper.UserMapper;

@WebMvcTest(UserController.class)
@ImportAutoConfiguration({
        SecurityAutoConfiguration.class,
        StudySpotSecurityAutoConfiguration.class
})
@Import({SecurityConfig.class, UserMapper.class})
@ActiveProfiles("test")
class UserControllerTest {

    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

    private static final UUID STUDENT_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID LIBRARIAN_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID ADMIN_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID BANNED_STUDENT_ID =
            UUID.fromString("00000000-0000-0000-0000-00000000b4a2");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private UserService userService;

    private String bearer(UUID userId, String role) {
        return "Bearer " + jwtService.issue(
                userId,
                "user" + userId + "@studyspot.local",
                List.of(role)
        ).value();
    }

    private static User user(UUID id, Role role) {
        return User.restore(
                id,
                "user" + id + "@studyspot.local",
                "User " + id,
                "$2a$hash",
                true,
                Set.of(role),
                NOW
        );
    }

    @Test
    void meWithoutTokenReturns401ProblemDetail() throws Exception {
        mvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void meWithBrokenTokenReturns401() throws Exception {
        mvc.perform(get("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer abc.def.ghi"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void anyLoggedInUserSeesOwnProfile() throws Exception {
        when(userService.get(STUDENT_ID)).thenReturn(user(STUDENT_ID, Role.STUDENT));

        mvc.perform(get("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, bearer(STUDENT_ID, "STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(STUDENT_ID.toString()))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void studentCannotListUsers() throws Exception {
        mvc.perform(get("/api/v1/users")
                        .header(HttpHeaders.AUTHORIZATION, bearer(STUDENT_ID, "STUDENT")))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(userService);
    }

    @Test
    void librarianCannotChangeRoles() throws Exception {
        mvc.perform(patch("/api/v1/users/" + STUDENT_ID + "/roles")
                        .header(HttpHeaders.AUTHORIZATION, bearer(LIBRARIAN_ID, "LIBRARIAN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"ADMIN\"]}"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(userService);
    }

    @Test
    void studentCannotDeactivateAccounts() throws Exception {
        mvc.perform(patch("/api/v1/users/" + BANNED_STUDENT_ID + "/deactivate")
                        .header(HttpHeaders.AUTHORIZATION, bearer(STUDENT_ID, "STUDENT")))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminSearchesUsersWithFiltersAndPaging() throws Exception {
        when(userService.search(eq(Role.STUDENT), eq("stud"), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(
                        List.of(user(STUDENT_ID, Role.STUDENT)),
                        PageRequest.of(0, 20),
                        1
                ));

        mvc.perform(get("/api/v1/users")
                        .param("role", "STUDENT")
                        .param("email", "stud")
                        .param("sort", "passwordHash,desc")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ADMIN_ID, "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(STUDENT_ID.toString()))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void adminChangesRoles() throws Exception {
        when(userService.changeRoles(
                STUDENT_ID,
                Set.of(Role.LIBRARIAN),
                ADMIN_ID
        )).thenReturn(user(STUDENT_ID, Role.LIBRARIAN));

        mvc.perform(patch("/api/v1/users/" + STUDENT_ID + "/roles")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ADMIN_ID, "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"LIBRARIAN\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles[0]").value("LIBRARIAN"));
    }

    @Test
    void emptyRoleListIsRejected() throws Exception {
        mvc.perform(patch("/api/v1/users/" + STUDENT_ID + "/roles")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ADMIN_ID, "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void adminDeactivatingThemselvesGets422() throws Exception {
        when(userService.deactivate(ADMIN_ID, ADMIN_ID))
                .thenThrow(new InvalidRoleChangeException("You cannot deactivate your own account"));

        mvc.perform(patch("/api/v1/users/" + ADMIN_ID + "/deactivate")
                        .header(HttpHeaders.AUTHORIZATION, bearer(ADMIN_ID, "ADMIN")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("You cannot deactivate your own account"));
    }
}
