package com.studyspot.penalty.persistence;

import com.studyspot.penalty.application.penalty.PenaltyAccountStore;
import com.studyspot.penalty.domain.PenaltyAccount;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class JpaPenaltyAccountStore implements PenaltyAccountStore {

    private final PenaltyAccountRepository repository;
    private final PenaltyAccountMapper mapper;

    public JpaPenaltyAccountStore(PenaltyAccountRepository repository, PenaltyAccountMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public Optional<PenaltyAccount> findByUserId(UUID userId) {
        return repository.findById(userId).map(mapper::toDomain);
    }

    @Override
    public void save(PenaltyAccount account) {
        PenaltyAccountEntity entity = repository.findById(account.userId())
                .orElseGet(() -> new PenaltyAccountEntity(account.userId()));
        mapper.copyInto(account, entity);
        repository.save(entity);
    }
}