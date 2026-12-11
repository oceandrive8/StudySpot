package com.studyspot.penalty.application.notification;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface NotificationStore {

    boolean add(UUID userId, Long reservationId, UUID sourceEventId, String type, String message);

    Page<NotificationView> findByUser(UUID userId, Pageable pageable);

    Optional<NotificationView> findById(UUID id);

    void markRead(UUID id, Instant now);
}