package com.studyspot.penalty.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.studyspot.penalty.domain.BookingCheck;
import com.studyspot.penalty.domain.PenaltyAccount;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PenaltyCheckServiceTest {

    static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");
    static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Mock PenaltyAccountStore accounts;
    @Mock NotificationStore notifications;

    PenaltyCheckService service() {
        return new PenaltyCheckService(accounts, notifications, CLOCK);
    }

    @Test
    void unknownUserPassesAndGetsNotification() {
        UUID user = UUID.randomUUID(), res = UUID.randomUUID();
        when(accounts.findByUserId(user)).thenReturn(Optional.empty());

        BookingCheck result = service().check(user, res);

        assertThat(result.allowed()).isTrue();
        verify(notifications).add(eq(user), eq(res), any());
    }

    @Test
    void blockedUserFailsWithoutNotification() {
        UUID user = UUID.randomUUID(), res = UUID.randomUUID();
        Instant until = NOW.plus(Duration.ofDays(3));
        when(accounts.findByUserId(user))
                .thenReturn(Optional.of(PenaltyAccount.restore(user, until, java.util.List.of())));

        BookingCheck result = service().check(user, res);

        assertThat(result.allowed()).isFalse();
        assertThat(result.blockedUntil()).isEqualTo(until);
        verify(notifications, never()).add(any(), any(), any());
    }

    @Test
    void expiredBlockPasses() {
        UUID user = UUID.randomUUID();
        when(accounts.findByUserId(user)).thenReturn(Optional.of(
                PenaltyAccount.restore(user, NOW.minusSeconds(1), java.util.List.of())));

        assertThat(service().check(user, UUID.randomUUID()).allowed()).isTrue();
    }
}