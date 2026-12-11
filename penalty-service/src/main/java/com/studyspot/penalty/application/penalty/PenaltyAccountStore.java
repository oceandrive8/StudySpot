package com.studyspot.penalty.application.penalty;

import com.studyspot.penalty.domain.PenaltyAccount;
import java.util.Optional;
import java.util.UUID;

public interface PenaltyAccountStore {
    Optional<PenaltyAccount> findByUserId(UUID userId);
    void save(PenaltyAccount account);
}