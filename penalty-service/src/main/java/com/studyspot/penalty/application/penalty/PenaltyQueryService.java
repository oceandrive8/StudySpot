package com.studyspot.penalty.application.penalty;

import com.studyspot.penalty.domain.PenaltyAccount;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PenaltyQueryService {

    private final PenaltyAccountStore accounts;
    private final PenaltyRecordQuery records;
    private final Clock clock;

    public PenaltyQueryService(PenaltyAccountStore accounts, PenaltyRecordQuery records, Clock clock) {
        this.accounts = accounts;
        this.records = records;
        this.clock = clock;
    }

    /** No account yet means a clean account: 0 points, not blocked. */
    @Transactional(readOnly = true)
    public AccountSummary getAccount(UUID userId) {
        Instant now = clock.instant();
        PenaltyAccount account = accounts.findByUserId(userId)
                .orElseGet(() -> PenaltyAccount.open(userId));
        boolean blocked = account.isBlocked(now);
        return new AccountSummary(userId,
                account.activePoints(now).value(),
                blocked,
                blocked ? account.blockedUntil() : null);
    }

    @Transactional(readOnly = true)
    public Page<RecordView> searchRecords(RecordSearchCriteria criteria, Pageable pageable) {
        return records.search(criteria, pageable);
    }

    /** Returns how many active points were removed. */
    @Transactional
    public int forgive(UUID userId) {
        return accounts.findByUserId(userId)
                .map(account -> {
                    int removed = account.forgive(clock).value();
                    accounts.save(account);
                    return removed;
                })
                .orElse(0);
    }
}