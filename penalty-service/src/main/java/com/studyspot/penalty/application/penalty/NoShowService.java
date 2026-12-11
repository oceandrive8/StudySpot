package com.studyspot.penalty.application.penalty;

import com.studyspot.penalty.domain.PenaltyAccount;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NoShowService {

    private final PenaltyAccountStore accounts;
    private final Clock clock;
    private final Counter penaltiesIssued;

    public NoShowService(PenaltyAccountStore accounts, Clock clock, MeterRegistry registry) {
        this.accounts = accounts;
        this.clock = clock;
        this.penaltiesIssued = Counter.builder("penalties_issued_total")
                .description("Penalty points issued for no-shows")
                .register(registry);
    }

    /** Called for ReservationNoShow. Returns false if this eventId was already processed. */
    @Transactional
    public boolean registerNoShow(UUID userId, Long reservationId, UUID eventId) {
        PenaltyAccount account = accounts.findByUserId(userId)
                .orElseGet(() -> PenaltyAccount.open(userId));

        boolean added = account.addNoShow(reservationId, eventId, clock);
        if (added) {
            accounts.save(account);
            penaltiesIssued.increment();
        }
        return added;
    }
}