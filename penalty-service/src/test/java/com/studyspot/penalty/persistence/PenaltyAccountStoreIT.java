package com.studyspot.penalty.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.studyspot.penalty.application.penalty.PenaltyAccountStore;
import com.studyspot.penalty.domain.PenaltyAccount;
import com.studyspot.penalty.domain.PenaltyPoints;
import com.studyspot.penalty.support.AbstractPostgresIT;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({JpaPenaltyAccountStore.class, PenaltyAccountMapper.class})
class PenaltyAccountStoreIT extends AbstractPostgresIT {

    // equal the UUID in V2__seed_demo_data.sql
    private static final UUID BANNED_STUDENT = UUID.fromString("00000000-0000-0000-0000-00000000b4a2");

    @Autowired PenaltyAccountStore store;
    @PersistenceContext EntityManager em;

    private void flushAndClear() {
        em.flush();
        em.clear();
    }

    @Test
    void seededBannedStudentFailsThePenaltyCheck() {
        PenaltyAccount account = store.findByUserId(BANNED_STUDENT).orElseThrow();

        assertThat(account.records()).hasSize(3);
        assertThat(account.activePoints(Instant.now())).isEqualTo(PenaltyPoints.of(3));
        assertThat(account.checkBooking(Instant.now()).allowed()).isFalse();
    }

    @Test
    void newAccountWithNoShowIsSavedAndLoadedBack() {
        UUID userId = UUID.randomUUID();
        Clock clock = Clock.fixed(Instant.parse("2026-12-10T10:00:00Z"), ZoneOffset.UTC);
        PenaltyAccount account = PenaltyAccount.open(userId);
        account.addNoShow(1L, UUID.randomUUID(), clock);

        store.save(account);
        flushAndClear();

        PenaltyAccount loaded = store.findByUserId(userId).orElseThrow();
        assertThat(loaded.records()).hasSize(1);
        assertThat(loaded.records().get(0).expiresAt()).isEqualTo(Instant.parse("2027-01-09T10:00:00Z"));
        assertThat(loaded.activePoints(clock.instant())).isEqualTo(PenaltyPoints.of(1));
    }

    @Test
    void forgiveIsPersistedAndKeepsTheHistory() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-10T10:00:00Z"), ZoneOffset.UTC);
        PenaltyAccount account = store.findByUserId(BANNED_STUDENT).orElseThrow();

        account.forgive(clock);
        store.save(account);
        flushAndClear();

        PenaltyAccount loaded = store.findByUserId(BANNED_STUDENT).orElseThrow();
        assertThat(loaded.blockedUntil()).isNull();
        assertThat(loaded.records()).hasSize(3);
        assertThat(loaded.activePoints(clock.instant())).isEqualTo(PenaltyPoints.ZERO);
    }
}