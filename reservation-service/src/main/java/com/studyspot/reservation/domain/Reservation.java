package com.studyspot.reservation.domain;

import com.studyspot.common.error.BusinessRuleException;
import com.studyspot.common.error.ConflictException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;


public class Reservation {

    public static final int MAX_ACTIVE_PER_USER = 3;

    private final Long id;
    private final UUID userId;
    private final Long roomId;
    private final TimeRange time;
    private final Instant createdAt;
    private ReservationStatus status;
    private String reason;
    private final List<Participant> participants;

    public Reservation(Long id, UUID userId, Long roomId, TimeRange time, ReservationStatus status,
                       String reason, Instant createdAt, List<Participant> participants) {
        this.id = id;
        this.userId = userId;
        this.roomId = roomId;
        this.time = time;
        this.status = status;
        this.reason = reason;
        this.createdAt = createdAt;
        this.participants = new ArrayList<>(participants);
    }

    public static Reservation create(UUID userId, Long roomId, TimeRange time, Instant now) {
        if (!time.start().isAfter(now)) {
            throw new BusinessRuleException("A reservation must start in the future");
        }
        return new Reservation(null, userId, roomId, time, ReservationStatus.PENDING, null, now, List.of());
    }

    public static void checkActiveLimit(long activeCount) {
        if (activeCount >= MAX_ACTIVE_PER_USER) {
            throw new BusinessRuleException("You already have " + MAX_ACTIVE_PER_USER + " active reservations");
        }
    }

    public void confirm() {
        if (status != ReservationStatus.PENDING) {
            throw new ConflictException("Only a PENDING reservation can be confirmed, this one is " + status);
        }
        status = ReservationStatus.CONFIRMED;
    }

    public void cancel(String reason) {
        if (!status.isActive()) {
            throw new ConflictException("Reservation is already " + status);
        }
        status = ReservationStatus.CANCELLED;
        this.reason = reason;
    }

    public void markNoShow(Instant now) {
        if (status != ReservationStatus.CONFIRMED) {
            throw new ConflictException("Only a CONFIRMED reservation can be a no-show, this one is " + status);
        }
        if (now.isBefore(time.start())) {
            throw new BusinessRuleException("The reservation has not started yet");
        }
        status = ReservationStatus.NO_SHOW;
    }

    public void addParticipant(String name, int roomCapacity) {
        if (!status.isActive()) {
            throw new ConflictException("Cannot add participants to a " + status + " reservation");
        }
        boolean exists = participants.stream().anyMatch(p -> p.name().equalsIgnoreCase(name));
        if (exists) {
            throw new ConflictException(name + " is already a participant");
        }
        if (participants.size() + 2 > roomCapacity) {
            throw new BusinessRuleException("The room holds " + roomCapacity + " people, the reservation is full");
        }
        participants.add(new Participant(null, name));
    }

    public boolean isOwnedBy(UUID user) {
        return userId.equals(user);
    }

    public Long getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public Long getRoomId() {
        return roomId;
    }

    public TimeRange getTime() {
        return time;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public String getReason() {
        return reason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<Participant> getParticipants() {
        return List.copyOf(participants);
    }
}
