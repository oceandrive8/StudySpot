package com.studyspot.penalty.application.notification;

import java.time.Clock;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private final NotificationStore notifications;
    private final Clock clock;

    public NotificationService(NotificationStore notifications, Clock clock) {
        this.notifications = notifications;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<NotificationView> myNotifications(UUID userId, Pageable pageable) {
        return notifications.findByUser(userId, pageable);
    }

    /** Ownership rule: only the owner can mark a notification as read. */
    @Transactional
    public void markRead(UUID notificationId, UUID currentUserId) {
        NotificationView n = notifications.findById(notificationId)
                .orElseThrow(() -> new NotificationNotFoundException(notificationId));
        if (!n.userId().equals(currentUserId)) {
            throw new NotificationAccessDeniedException(notificationId);
        }
        notifications.markRead(notificationId, clock.instant());
    }
    @Transactional
    public void recordCancelled(UUID userId, Long reservationId, UUID eventId, String reason) {
        String message = "Your reservation was cancelled"
                + (reason == null || reason.isBlank() ? "" : ": " + reason);
        if (message.length() > 500) {
            message = message.substring(0, 500);
        }
        notifications.add(userId, reservationId, eventId, NotificationTypes.RESERVATION_CANCELLED, message);
    }
}