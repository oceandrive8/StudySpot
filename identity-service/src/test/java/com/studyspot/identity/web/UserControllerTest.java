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

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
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
import com.studyspot.identity.application.UserService;
import com.studyspot.identity.config.SecurityConfig;
import com.studyspot.identity.domain.InvalidRoleChangeException;
import com.studyspot.identity.domain.Role;
import com.studyspot.identity.domain.User;
import com.studyspot.identity.web.mapper.UserMapper;

// Токены настоящие (JwtService), поэтому проверяется вся цепочка: подпись, роли, @PreAuthorize.
@WebMvcTest(UserController.class)
@Import({SecurityConfig.class, UserMapper.class})
@ActiveProfiles("test")
class UserControllerTest {
    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private UserService userService;

    private String bearer(long userId, String role) {
        return "Bearer " + jwtService.issue(userId, "user" + userId + "@studyspot.local", List.of(role)).value();
    }

    private static User user(long id, Role role) {
        return User.restore(id, "user" + id + "@studyspot.local", "User " + id, "$2a$hash", true, Set.of(role), NOW);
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
        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer abc.def.ghi"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void anyLoggedInUserSeesOwnProfile() throws Exception {
        when(userService.get(1L)).thenReturn(user(1, Role.STUDENT));

        mvc.perform(get("/api/v1/users/me").header(HttpHeaders.AUTHORIZATION, bearer(1, "STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void studentCannotListUsers() throws Exception {
        mvc.perform(get("/api/v1/users").header(HttpHeaders.AUTHORIZATION, bearer(1, "STUDENT")))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403));
        verifyNoInteractions(userService);
    }

    @Test
    void librarianCannotChangeRoles() throws Exception {
        mvc.perform(patch("/api/v1/users/1/roles")
                        .header(HttpHeaders.AUTHORIZATION, bearer(2, "LIBRARIAN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"ADMIN\"]}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(userService);
    }

    @Test
    void studentCannotDeactivateAccounts() throws Exception {
        mvc.perform(patch("/api/v1/users/4/deactivate").header(HttpHeaders.AUTHORIZATION, bearer(1, "STUDENT")))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminSearchesUsersWithFiltersAndPaging() throws Exception {
        when(userService.search(eq(Role.STUDENT), eq("stud"), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(user(1, Role.STUDENT)), PageRequest.of(0, 20), 1));

        mvc.perform(get("/api/v1/users")
                        .param("role", "STUDENT")
                        .param("email", "stud")
                        .param("sort", "passwordHash,desc")
                        .header(HttpHeaders.AUTHORIZATION, bearer(3, "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void adminChangesRoles() throws Exception {
        when(userService.changeRoles(1L, Set.of(Role.LIBRARIAN), 3L)).thenReturn(user(1, Role.LIBRARIAN));

        mvc.perform(patch("/api/v1/users/1/roles")
                        .header(HttpHeaders.AUTHORIZATION, bearer(3, "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"LIBRARIAN\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles[0]").value("LIBRARIAN"));
    }

    @Test
    void emptyRoleListIsRejected() throws Exception {
        mvc.perform(patch("/api/v1/users/1/roles")
                        .header(HttpHeaders.AUTHORIZATION, bearer(3, "ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void adminDeactivatingThemselvesGets422() throws Exception {
        when(userService.deactivate(3L, 3L))
                .thenThrow(new InvalidRoleChangeException("You cannot deactivate your own account"));

        mvc.perform(patch("/api/v1/users/3/deactivate").header(HttpHeaders.AUTHORIZATION, bearer(3, "ADMIN")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("You cannot deactivate your own account"));
    }
}
