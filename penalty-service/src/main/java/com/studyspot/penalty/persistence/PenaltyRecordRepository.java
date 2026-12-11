package com.studyspot.penalty.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface PenaltyRecordRepository
        extends JpaRepository<PenaltyRecordEntity, Long>, JpaSpecificationExecutor<PenaltyRecordEntity> { }