package com.studyspot.penalty.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class PenaltyRecord {

    private final Long id;
    private final Long reservationId;
    private final UUID sourceEventId;      // eventId of ReservationNoShow, for idempotency
    private final PenaltyReason reason;
    private final int points;
    private final Instant createdAt;
    private Instant expiresAt;

    private PenaltyRecord(Long id, Long reservationId, UUID sourceEventId, PenaltyReason reason,
                          int points, Instant createdAt, Instant expiresAt) {
        this.id = id;
        this.reservationId = Objects.requireNonNull(reservationId, "reservationId");
        this.sourceEventId = Objects.requireNonNull(sourceEventId, "sourceEventId");
        this.reason = Objects.requireNonNull(reason, "reason");
        this.points = points;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt");
        if (points < 1) {
            throw new IllegalArgumentException("A penalty record carries at least 1 point");
        }
        if (!expiresAt.isAfter(createdAt)) {
            throw new IllegalArgumentException("expiresAt must be after createdAt");
        }
    }

    static PenaltyRecord noShow(Long reservationId, UUID sourceEventId, Instant now) {
        return new PenaltyRecord(null, reservationId, sourceEventId, PenaltyReason.NO_SHOW,
                1, now, now.plus(PenaltyPolicy.POINT_VALIDITY));
    }

    public static PenaltyRecord restore(Long id, Long reservationId, UUID sourceEventId, PenaltyReason reason,
                                        int points, Instant createdAt, Instant expiresAt) {
        return new PenaltyRecord(id, reservationId, sourceEventId, reason, points, createdAt, expiresAt);
    }

    public boolean isActiveAt(Instant now) {
        return expiresAt.isAfter(now);
    }

    /** Used by forgive: ends the point now but keeps the record for history. */
    void expire(Instant now) {
        if (isActiveAt(now)) {
            expiresAt = now.isAfter(createdAt) ? now : createdAt.plusNanos(1);
        }
    }

    public Long id() { return id; }
    public Long reservationId() { return reservationId; }
    public UUID sourceEventId() { return sourceEventId; }
    public PenaltyReason reason() { return reason; }
    public int points() { return points; }
    public Instant createdAt() { return createdAt; }
    public Instant expiresAt() { return expiresAt; }
}