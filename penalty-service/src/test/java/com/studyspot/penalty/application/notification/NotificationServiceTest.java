package com.studyspot.penalty.application.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");
    static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Mock
    NotificationStore store;

    NotificationService service() {
        return new NotificationService(store, CLOCK);
    }

    NotificationView viewOf(UUID id, UUID owner) {
        return new NotificationView(id, owner, 1L,
                NotificationTypes.RESERVATION_ACCEPTED, "msg", NOW, null);
    }

    @Test
    void ownerCanMarkAsRead() {
        UUID id = UUID.randomUUID(), owner = UUID.randomUUID();
        when(store.findById(id)).thenReturn(Optional.of(viewOf(id, owner)));

        service().markRead(id, owner);

        verify(store).markRead(id, NOW);
    }

    @Test
    void otherUserIsRejected() {
        UUID id = UUID.randomUUID();
        when(store.findById(id)).thenReturn(Optional.of(viewOf(id, UUID.randomUUID())));

        assertThatThrownBy(() -> service().markRead(id, UUID.randomUUID()))
                .isInstanceOf(NotificationAccessDeniedException.class);
        verify(store, never()).markRead(any(), any());
    }

    @Test
    void missingNotificationIsNotFound() {
        UUID id = UUID.randomUUID();
        when(store.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service().markRead(id, UUID.randomUUID()))
                .isInstanceOf(NotificationNotFoundException.class);
    }
    @Test
    void cancelledReservationStoresNotificationWithReason() {
        UUID user = UUID.randomUUID(), event = UUID.randomUUID();

        service().recordCancelled(user, 1L, event, "Account is blocked");

        verify(store).add(user, 1L, event, NotificationTypes.RESERVATION_CANCELLED,
                "Your reservation was cancelled: Account is blocked");
    }
}