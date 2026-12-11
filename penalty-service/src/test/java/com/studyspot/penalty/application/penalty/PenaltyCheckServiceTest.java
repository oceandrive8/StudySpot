package com.studyspot.penalty.application.penalty;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.studyspot.penalty.application.notification.NotificationStore;
import com.studyspot.penalty.application.notification.NotificationTypes;
import com.studyspot.penalty.domain.BookingCheck;
import com.studyspot.penalty.domain.PenaltyAccount;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PenaltyCheckServiceTest {

    static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");
    static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Mock
    PenaltyAccountStore accounts;
    @Mock
    NotificationStore notifications;

    PenaltyCheckService service() {
        return new PenaltyCheckService(accounts, notifications, CLOCK);
    }

    @Test
    void unknownUserPassesAndGetsNotification() {
        UUID user = UUID.randomUUID(), event = UUID.randomUUID();
        Long res = 1L;
        when(accounts.findByUserId(user)).thenReturn(Optional.empty());

        BookingCheck result = service().check(user, res, event);

        assertThat(result.allowed()).isTrue();
        verify(notifications).add(eq(user), eq(res), eq(event),
                eq(NotificationTypes.RESERVATION_ACCEPTED), any());
    }

    @Test
    void blockedUserFailsWithoutNotification() {
        UUID user = UUID.randomUUID();
        Instant until = NOW.plus(Duration.ofDays(3));
        when(accounts.findByUserId(user))
                .thenReturn(Optional.of(PenaltyAccount.restore(user, until, List.of())));

        BookingCheck result = service().check(user, 1L, UUID.randomUUID());

        assertThat(result.allowed()).isFalse();
        assertThat(result.blockedUntil()).isEqualTo(until);
        verify(notifications, never()).add(any(), any(), any(), any(), any());
    }

    @Test
    void expiredBlockPasses() {
        UUID user = UUID.randomUUID();
        when(accounts.findByUserId(user)).thenReturn(Optional.of(
                PenaltyAccount.restore(user, NOW.minusSeconds(1), List.of())));

        assertThat(service().check(user, 1L, UUID.randomUUID()).allowed()).isTrue();
    }
}