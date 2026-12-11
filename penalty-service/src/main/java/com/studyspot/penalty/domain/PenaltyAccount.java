package com.studyspot.penalty.domain;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;


public class PenaltyAccount {

    private final UUID userId;
    private final List<PenaltyRecord> records;
    private Instant blockedUntil;          // null = never blocked

    private PenaltyAccount(UUID userId, Instant blockedUntil, List<PenaltyRecord> records) {
        this.userId = Objects.requireNonNull(userId, "userId");
        this.blockedUntil = blockedUntil;
        this.records = new ArrayList<>(records);
    }


    public static PenaltyAccount open(UUID userId) {
        return new PenaltyAccount(userId, null, List.of());
    }


    public static PenaltyAccount restore(UUID userId, Instant blockedUntil, List<PenaltyRecord> records) {
        return new PenaltyAccount(userId, blockedUntil, records);
    }


    public boolean addNoShow(Long reservationId, UUID eventId, Clock clock) {
        Objects.requireNonNull(eventId, "eventId");
        boolean alreadyProcessed = records.stream().anyMatch(r -> eventId.equals(r.sourceEventId()));
        if (alreadyProcessed) {
            return false;
        }

        Instant now = clock.instant();
        records.add(PenaltyRecord.noShow(reservationId, eventId, now));

        if (activePoints(now).isAtLeast(PenaltyPolicy.BLOCK_THRESHOLD)) {
            Instant newBlock = now.plus(PenaltyPolicy.BLOCK_DURATION);
            if (blockedUntil == null || newBlock.isAfter(blockedUntil)) {
                blockedUntil = newBlock;
            }
        }
        return true;
    }


    public BookingCheck checkBooking(Instant now) {
        return isBlocked(now) ? BookingCheck.blocked(blockedUntil) : BookingCheck.passed();
    }

    public boolean isBlocked(Instant now) {
        return blockedUntil != null && blockedUntil.isAfter(now);
    }

    public PenaltyPoints activePoints(Instant now) {
        int total = records.stream()
                .filter(r -> r.isActiveAt(now))
                .mapToInt(PenaltyRecord::points)
                .sum();
        return PenaltyPoints.of(total);
    }

    public PenaltyPoints forgive(Clock clock) {
        Instant now = clock.instant();
        PenaltyPoints removed = activePoints(now);
        records.forEach(r -> r.expire(now));
        blockedUntil = null;
        return removed;
    }

    public UUID userId() { return userId; }
    public Instant blockedUntil() { return blockedUntil; }
    public List<PenaltyRecord> records() { return Collections.unmodifiableList(records); }
}