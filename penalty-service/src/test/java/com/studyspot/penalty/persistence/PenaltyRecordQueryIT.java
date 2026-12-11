package com.studyspot.penalty.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.studyspot.penalty.application.penalty.PenaltyAccountStore;
import com.studyspot.penalty.application.penalty.RecordSearchCriteria;
import com.studyspot.penalty.application.penalty.RecordView;
import com.studyspot.penalty.domain.PenaltyAccount;
import com.studyspot.penalty.domain.PenaltyReason;
import com.studyspot.penalty.support.AbstractPostgresIT;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({JpaPenaltyAccountStore.class, PenaltyAccountMapper.class, JpaPenaltyRecordQuery.class})
class PenaltyRecordQueryIT extends AbstractPostgresIT {

    @Autowired PenaltyAccountStore accounts;
    @Autowired JpaPenaltyRecordQuery query;
    @Autowired EntityManager em;

    static final Instant T0 = Instant.parse("2026-12-01T10:00:00Z");

    private static Clock at(int daysAfterT0) {
        return Clock.fixed(T0.plusSeconds(daysAfterT0 * 86_400L), ZoneOffset.UTC);
    }

    /** Creates an account with one no-show per given day offset, then flushes and clears
     *  so that the search reads the records from the database (userId is filled on load). */
    private UUID accountWithNoShows(int... days) {
        UUID user = UUID.randomUUID();
        PenaltyAccount account = PenaltyAccount.open(user);
        long reservationId = 1;
        for (int d : days) {
            account.addNoShow(reservationId++, UUID.randomUUID(), at(d));
        }
        accounts.save(account);
        em.flush();
        em.clear();
        return user;
    }

    @Test
    void filtersByUser() {
        UUID a = accountWithNoShows(0, 1);
        accountWithNoShows(2);

        Page<RecordView> page = query.search(
                new RecordSearchCriteria(a, null, null, null), PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getContent()).allMatch(r -> r.userId().equals(a));
    }

    @Test
    void filtersByDateRangeFromInclusiveToExclusive() {
        UUID user = accountWithNoShows(0, 5, 10);

        Page<RecordView> page = query.search(
                new RecordSearchCriteria(user, T0.plusSeconds(5 * 86_400L), T0.plusSeconds(10 * 86_400L), null),
                PageRequest.of(0, 10));

        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getContent().get(0).createdAt()).isEqualTo(T0.plusSeconds(5 * 86_400L));
    }

    @Test
    void filtersByReason() {
        UUID user = accountWithNoShows(0, 1);

        Page<RecordView> page = query.search(
                new RecordSearchCriteria(user, null, null, PenaltyReason.NO_SHOW),
                PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isEqualTo(2);
    }

    @Test
    void sortsNewestFirstByDefaultAndPages() {
        UUID user = accountWithNoShows(0, 1, 2);

        Page<RecordView> first = query.search(
                new RecordSearchCriteria(user, null, null, null), PageRequest.of(0, 2));
        Page<RecordView> second = query.search(
                new RecordSearchCriteria(user, null, null, null), PageRequest.of(1, 2));

        assertThat(first.getTotalElements()).isEqualTo(3);
        assertThat(first.getContent()).hasSize(2);
        assertThat(first.getContent().get(0).createdAt()).isAfter(first.getContent().get(1).createdAt());
        assertThat(second.getContent()).hasSize(1);
    }

    @Test
    void searchDoesNotCauseNPlusOne() {
        UUID user = accountWithNoShows(0, 1, 2, 3, 4);
        Statistics stats = em.getEntityManagerFactory()
                .unwrap(SessionFactory.class).getStatistics();
        stats.clear();

        query.search(new RecordSearchCriteria(user, null, null, null), PageRequest.of(0, 3));


        assertThat(stats.getPrepareStatementCount()).isLessThanOrEqualTo(2);
    }
}