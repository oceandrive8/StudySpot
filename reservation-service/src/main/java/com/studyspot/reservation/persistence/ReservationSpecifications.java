package com.studyspot.reservation.persistence;

import com.studyspot.reservation.application.ReservationSearchCriteria;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

public final class ReservationSpecifications {

    private ReservationSpecifications() {
    }

    public static Specification<ReservationEntity> matching(ReservationSearchCriteria criteria) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (criteria.roomId() != null) {
                predicates.add(cb.equal(root.get("roomId"), criteria.roomId()));
            }
            if (criteria.userId() != null) {
                predicates.add(cb.equal(root.get("userId"), criteria.userId()));
            }
            if (criteria.status() != null) {
                predicates.add(cb.equal(root.get("status"), criteria.status()));
            }
            if (criteria.from() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("startTime"), criteria.from()));
            }
            if (criteria.to() != null) {
                predicates.add(cb.lessThan(root.get("startTime"), criteria.to()));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
