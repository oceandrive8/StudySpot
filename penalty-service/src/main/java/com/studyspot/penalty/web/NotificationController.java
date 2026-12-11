
package com.studyspot.penalty.web;

import com.studyspot.penalty.application.notification.NotificationService;
import com.studyspot.penalty.application.notification.NotificationView;
import com.studyspot.penalty.web.dto.NotificationResponse;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping("/me")
    public Page<NotificationResponse> myNotifications(
            @AuthenticationPrincipal Jwt jwt,
            Pageable pageable) {

        UUID userId = UUID.fromString(jwt.getSubject());

        return notificationService.myNotifications(userId, pageable)
                .map(this::toResponse);
    }

    @PatchMapping("/{id}/read")
    public void markRead(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt) {

        UUID userId = UUID.fromString(jwt.getSubject());

        notificationService.markRead(id, userId);
    }

    private NotificationResponse toResponse(NotificationView notification) {
        return new NotificationResponse(
                notification.id(),
                notification.userId(),
                notification.reservationId(),
                notification.type(),
                notification.message(),
                notification.createdAt(),
                notification.readAt()
        );
    }
}


