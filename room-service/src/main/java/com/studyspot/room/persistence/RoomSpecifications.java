package com.studyspot.room.persistence;

import com.studyspot.room.application.RoomSearchCriteria;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

/** Builds the WHERE clause of the room search from optional filters. */
public final class RoomSpecifications {

    private RoomSpecifications() {
    }

    public static Specification<RoomEntity> matching(RoomSearchCriteria criteria) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (criteria.minCapacity() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("capacity"), criteria.minCapacity()));
            }
            if (criteria.floor() != null) {
                predicates.add(cb.equal(root.get("floor"), criteria.floor()));
            }
            if (criteria.active() != null) {
                predicates.add(cb.equal(root.get("active"), criteria.active()));
            }
            if (criteria.equipmentType() != null) {
                // EXISTS (select 1 from equipment e where e.room = room and e.type = :type)
                Subquery<Long> sub = query.subquery(Long.class);
                Root<EquipmentEntity> e = sub.from(EquipmentEntity.class);
                sub.select(e.get("id")).where(
                        cb.equal(e.get("room"), root),
                        cb.equal(e.get("type"), criteria.equipmentType()));
                predicates.add(cb.exists(sub));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
