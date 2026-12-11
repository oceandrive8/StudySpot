package com.studyspot.penalty.persistence;

import com.studyspot.penalty.application.penalty.PenaltyRecordQuery;
import com.studyspot.penalty.application.penalty.RecordSearchCriteria;
import com.studyspot.penalty.application.penalty.RecordView;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

@Component
class JpaPenaltyRecordQuery implements PenaltyRecordQuery {

    private final PenaltyRecordRepository repository;

    JpaPenaltyRecordQuery(PenaltyRecordRepository repository) {
        this.repository = repository;
    }

    @Override
    public Page<RecordView> search(RecordSearchCriteria c, Pageable pageable) {
        Specification<PenaltyRecordEntity> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (c.userId() != null) p.add(cb.equal(root.get("userId"), c.userId()));
            if (c.from() != null)   p.add(cb.greaterThanOrEqualTo(root.get("createdAt"), c.from()));
            if (c.to() != null)     p.add(cb.lessThan(root.get("createdAt"), c.to()));
            if (c.reason() != null) p.add(cb.equal(root.get("reason"), c.reason()));
            return cb.and(p.toArray(Predicate[]::new));
        };

        Pageable page = pageable.getSort().isSorted()
                ? pageable
                : PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                Sort.by("createdAt").descending());

        return repository.findAll(spec, page).map(e -> new RecordView(
                e.getId(), e.getUserId(), e.getReservationId(), e.getReason(),
                e.getPoints(), e.getCreatedAt(), e.getExpiresAt()));
    }
}