package com.studyspot.penalty.persistence;

import com.studyspot.penalty.application.notification.NotificationStore;
import com.studyspot.penalty.application.notification.NotificationView;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

@Component
class JpaNotificationStore implements NotificationStore {

    private final NotificationRepository repository;
    private final Clock clock;

    JpaNotificationStore(NotificationRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    public boolean add(UUID userId, Long reservationId, UUID sourceEventId, String type, String message) {
        if (sourceEventId != null && repository.existsBySourceEventId(sourceEventId)) {
            return false;
        }
        repository.save(new NotificationEntity(userId, reservationId, sourceEventId,
                type, message, clock.instant()));
        return true;
    }

    @Override
    public Page<NotificationView> findByUser(UUID userId, Pageable pageable) {
        Pageable unsorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
        return repository.findByUserIdOrderByCreatedAtDesc(userId, unsorted).map(this::toView);
    }

    @Override
    public Optional<NotificationView> findById(UUID id) {
        return repository.findById(id).map(this::toView);
    }

    @Override
    public void markRead(UUID id, Instant now) {
        repository.findById(id).ifPresent(e -> e.markRead(now)); // saved by dirty checking
    }

    private NotificationView toView(NotificationEntity e) {
        return new NotificationView(e.getId(), e.getUserId(), e.getReservationId(),
                e.getType(), e.getMessage(), e.getCreatedAt(), e.getReadAt());
    }
}