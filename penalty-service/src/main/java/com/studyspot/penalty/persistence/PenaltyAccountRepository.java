package com.studyspot.penalty.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PenaltyAccountRepository extends JpaRepository<PenaltyAccountEntity, UUID> {

    /** Loads the account together with its records in one query (no lazy loading, no N+1). */
    @Override
    @EntityGraph(attributePaths = "records")
    Optional<PenaltyAccountEntity> findById(UUID userId);
}