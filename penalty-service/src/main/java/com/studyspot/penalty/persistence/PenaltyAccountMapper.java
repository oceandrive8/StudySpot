package com.studyspot.penalty.persistence;

import com.studyspot.penalty.domain.PenaltyAccount;
import com.studyspot.penalty.domain.PenaltyRecord;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class PenaltyAccountMapper {

    public PenaltyAccount toDomain(PenaltyAccountEntity entity) {
        var records = entity.getRecords().stream()
                .map(r -> PenaltyRecord.restore(r.getId(), r.getReservationId(), r.getSourceEventId(),
                        r.getReason(), r.getPoints(), r.getCreatedAt(), r.getExpiresAt()))
                .toList();
        return PenaltyAccount.restore(entity.getUserId(), entity.getBlockedUntil(), records);
    }

    /** Copies the domain state into the entity: new records are added, changed expiry dates are updated. */
    public void copyInto(PenaltyAccount domain, PenaltyAccountEntity entity) {
        entity.setBlockedUntil(domain.blockedUntil());

        Map<UUID, PenaltyRecordEntity> existing = entity.getRecords().stream()
                .collect(Collectors.toMap(PenaltyRecordEntity::getSourceEventId, Function.identity()));

        for (PenaltyRecord r : domain.records()) {
            PenaltyRecordEntity found = existing.get(r.sourceEventId());
            if (found != null) {
                found.setExpiresAt(r.expiresAt());          // forgive changes only this
            } else {
                entity.addRecord(new PenaltyRecordEntity(r.reservationId(), r.sourceEventId(),
                        r.reason(), r.points(), r.createdAt(), r.expiresAt()));
            }
        }
    }
}