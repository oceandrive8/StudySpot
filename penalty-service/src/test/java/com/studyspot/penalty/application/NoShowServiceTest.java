package com.studyspot.penalty.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.studyspot.penalty.domain.PenaltyAccount;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NoShowServiceTest {

    static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");
    static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Mock PenaltyAccountStore accounts;
    SimpleMeterRegistry registry = new SimpleMeterRegistry();

    NoShowService service() {
        return new NoShowService(accounts, CLOCK, registry);
    }

    @Test
    void firstNoShowCreatesAccountAndSavesOnePoint() {
        UUID user = UUID.randomUUID();
        when(accounts.findByUserId(user)).thenReturn(Optional.empty());

        boolean added = service().registerNoShow(user, UUID.randomUUID(), UUID.randomUUID());

        assertThat(added).isTrue();
        ArgumentCaptor<PenaltyAccount> saved = ArgumentCaptor.forClass(PenaltyAccount.class);
        verify(accounts).save(saved.capture());
        assertThat(saved.getValue().activePoints(NOW).value()).isEqualTo(1);
        assertThat(registry.counter("penalties_issued_total").count()).isEqualTo(1.0);
    }

    @Test
    void thirdNoShowBlocksAccount() {
        UUID user = UUID.randomUUID();
        PenaltyAccount account = PenaltyAccount.open(user);
        account.addNoShow(UUID.randomUUID(), UUID.randomUUID(), CLOCK);
        account.addNoShow(UUID.randomUUID(), UUID.randomUUID(), CLOCK);
        when(accounts.findByUserId(user)).thenReturn(Optional.of(account));

        service().registerNoShow(user, UUID.randomUUID(), UUID.randomUUID());

        assertThat(account.isBlocked(NOW)).isTrue();
        verify(accounts).save(account);
    }

    @Test
    void duplicateEventIsIgnored() {
        UUID user = UUID.randomUUID(), event = UUID.randomUUID();
        PenaltyAccount account = PenaltyAccount.open(user);
        account.addNoShow(UUID.randomUUID(), event, CLOCK);
        when(accounts.findByUserId(user)).thenReturn(Optional.of(account));

        boolean added = service().registerNoShow(user, UUID.randomUUID(), event);

        assertThat(added).isFalse();
        verify(accounts, never()).save(any());
        assertThat(registry.counter("penalties_issued_total").count()).isZero();
    }
}