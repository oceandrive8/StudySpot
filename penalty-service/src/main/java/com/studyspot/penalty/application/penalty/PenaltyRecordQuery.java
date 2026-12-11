package com.studyspot.penalty.application.penalty;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface PenaltyRecordQuery {
    Page<RecordView> search(RecordSearchCriteria criteria, Pageable pageable);
}