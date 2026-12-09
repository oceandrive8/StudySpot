
package com.studyspot.penalty.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.studyspot.penalty.application.AccountSummary;
import com.studyspot.penalty.application.PenaltyQueryService;
import com.studyspot.penalty.application.RecordSearchCriteria;
import com.studyspot.penalty.application.RecordView;
import com.studyspot.penalty.domain.PenaltyReason;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.security.oauth2.jwt.Jwt;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import com.studyspot.penalty.config.SecurityConfig;

@WebMvcTest(PenaltyController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties =
        "studyspot.jwt.secret=01234567890123456789012345678901")
class PenaltyControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    PenaltyQueryService penaltyQueryService;

    @Test
    @WithMockUser
    void getMyAccountReturnsAccountSummary() throws Exception {
        UUID userId = UUID.randomUUID();

        when(penaltyQueryService.getAccount(userId))
                .thenReturn(new AccountSummary(userId, 2, false, null));

        mockMvc.perform(get("/api/v1/penalties/me")
                        .with(jwt().jwt(token -> token.subject(userId.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(userId.toString()))
                .andExpect(jsonPath("$.activePoints").value(2))
                .andExpect(jsonPath("$.blocked").value(false));
    }

    @Test
    @WithMockUser(roles = "LIBRARIAN")
    void librarianCanGetAnotherAccount() throws Exception {
        UUID userId = UUID.randomUUID();

        when(penaltyQueryService.getAccount(userId))
                .thenReturn(new AccountSummary(userId, 1, false, null));

        mockMvc.perform(get("/api/v1/penalties/accounts/{userId}", userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activePoints").value(1));
    }

    @Test
    @WithMockUser(roles = "STUDENT")
    void studentCannotGetAnotherAccount() throws Exception {
        UUID userId = UUID.randomUUID();

        mockMvc.perform(get("/api/v1/penalties/accounts/{userId}", userId))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminCanForgiveAccount() throws Exception {
        UUID userId = UUID.randomUUID();

        when(penaltyQueryService.forgive(userId)).thenReturn(3);

        mockMvc.perform(post("/api/v1/penalties/accounts/{userId}/forgive", userId)
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(3));

        verify(penaltyQueryService).forgive(userId);
    }

    @Test
    @WithMockUser(roles = "STUDENT")
    void studentCannotForgiveAccount() throws Exception {
        UUID userId = UUID.randomUUID();

        mockMvc.perform(post("/api/v1/penalties/accounts/{userId}/forgive", userId)
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    void unauthenticatedUserCannotAccessEndpoint() throws Exception {
        mockMvc.perform(get("/api/v1/penalties/me"))
                .andExpect(status().isUnauthorized());
    }
}
