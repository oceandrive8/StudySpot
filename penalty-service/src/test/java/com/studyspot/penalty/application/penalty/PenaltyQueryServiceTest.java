package com.studyspot.penalty.application.penalty;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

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
class PenaltyQueryServiceTest {

    static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");
    static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Mock
    PenaltyAccountStore accounts;
    @Mock
    PenaltyRecordQuery records;

    PenaltyQueryService service() {
        return new PenaltyQueryService(accounts, records, CLOCK);
    }

    @Test
    void unknownUserHasCleanAccount() {
        UUID user = UUID.randomUUID();
        when(accounts.findByUserId(user)).thenReturn(Optional.empty());

        AccountSummary s = service().getAccount(user);

        assertThat(s.activePoints()).isZero();
        assertThat(s.blocked()).isFalse();
        assertThat(s.blockedUntil()).isNull();
    }

    @Test
    void blockedUserShowsBlockedUntil() {
        UUID user = UUID.randomUUID();
        Instant until = NOW.plus(Duration.ofDays(3));
        when(accounts.findByUserId(user))
                .thenReturn(Optional.of(PenaltyAccount.restore(user, until, List.of())));

        AccountSummary s = service().getAccount(user);

        assertThat(s.blocked()).isTrue();
        assertThat(s.blockedUntil()).isEqualTo(until);
    }

    @Test
    void forgiveRemovesPointsAndUnblocks() {
        UUID user = UUID.randomUUID();
        PenaltyAccount account = PenaltyAccount.open(user);
        for (int i = 0; i < 3; i++) {
            account.addNoShow((long) i + 1, UUID.randomUUID(), CLOCK);
        }
        when(accounts.findByUserId(user)).thenReturn(Optional.of(account));

        int removed = service().forgive(user);

        assertThat(removed).isEqualTo(3);
        assertThat(account.isBlocked(NOW)).isFalse();
        verify(accounts).save(account);
    }

    @Test
    void forgiveUnknownUserDoesNothing() {
        UUID user = UUID.randomUUID();
        when(accounts.findByUserId(user)).thenReturn(Optional.empty());

        assertThat(service().forgive(user)).isZero();
        verify(accounts, never()).save(any());
    }
}