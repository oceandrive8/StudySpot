package com.studyspot.penalty.web;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.studyspot.penalty.application.NotificationService;
import com.studyspot.penalty.application.NotificationView;
import com.studyspot.penalty.config.SecurityConfig;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(NotificationController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties =
        "studyspot.jwt.secret=01234567890123456789012345678901")
class NotificationControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    NotificationService notificationService;

    @Test
    void authenticatedUserCanGetMyNotifications() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID notificationId = UUID.randomUUID();
        UUID reservationId = UUID.randomUUID();

        NotificationView notification = new NotificationView(
                notificationId,
                userId,
                reservationId,
                "PENALTY",
                "You received a penalty.",
                Instant.parse("2026-12-09T10:00:00Z"),
                null
        );

        Page<NotificationView> page =
                new PageImpl<>(List.of(notification));

        when(notificationService.myNotifications(
                org.mockito.ArgumentMatchers.eq(userId),
                org.mockito.ArgumentMatchers.any()))
                .thenReturn(page);

        mockMvc.perform(get("/api/v1/notifications/me")
                        .with(jwt().jwt(token ->
                                token.subject(userId.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id")
                        .value(notificationId.toString()))
                .andExpect(jsonPath("$.content[0].userId")
                        .value(userId.toString()))
                .andExpect(jsonPath("$.content[0].message")
                        .value("You received a penalty."));
    }

    @Test
    void unauthenticatedUserCannotGetNotifications() throws Exception {
        mockMvc.perform(get("/api/v1/notifications/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void userCanMarkNotificationAsRead() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID notificationId = UUID.randomUUID();

        mockMvc.perform(patch(
                        "/api/v1/notifications/{id}/read",
                        notificationId)
                        .with(jwt().jwt(token ->
                                token.subject(userId.toString())))
                        .with(csrf()))
                .andExpect(status().isOk());

        verify(notificationService)
                .markRead(notificationId, userId);
    }

    @Test
    void unauthenticatedUserCannotMarkNotificationAsRead()
            throws Exception {
        UUID notificationId = UUID.randomUUID();

        mockMvc.perform(patch(
                        "/api/v1/notifications/{id}/read",
                        notificationId)
                        .with(csrf()))
                .andExpect(status().isUnauthorized());
    }
}
