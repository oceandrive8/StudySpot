package com.studyspot.reservation.persistence.entity;

import com.studyspot.reservation.domain.Participant;
import com.studyspot.reservation.domain.Reservation;
import com.studyspot.reservation.domain.ReservationStatus;
import com.studyspot.reservation.domain.TimeRange;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "reservations")
public class ReservationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "room_id", nullable = false)
    private Long roomId;

    @Column(name = "start_time", nullable = false)
    private Instant startTime;

    @Column(name = "end_time", nullable = false)
    private Instant endTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReservationStatus status;

    @Column(columnDefinition = "text")
    private String reason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @OneToMany(
            mappedBy = "reservation",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<ParticipantEntity> participants = new ArrayList<>();

    protected ReservationEntity() {
    }

    public static ReservationEntity fromDomain(Reservation reservation) {
        ReservationEntity entity = new ReservationEntity();

        entity.id = reservation.getId();
        entity.userId = reservation.getUserId();
        entity.roomId = reservation.getRoomId();
        entity.startTime = reservation.getTime().start();
        entity.endTime = reservation.getTime().end();
        entity.status = reservation.getStatus();
        entity.reason = reservation.getReason();
        entity.createdAt = reservation.getCreatedAt();

        for (Participant participant : reservation.getParticipants()) {
            entity.addParticipant(participant.name());
        }

        return entity;
    }

    public Reservation toDomain() {
        List<Participant> domainParticipants = participants.stream()
                .map(p -> new Participant(p.getId(), p.getName()))
                .toList();

        return new Reservation(
                id,
                userId,
                roomId,
                new TimeRange(startTime, endTime),
                status,
                reason,
                createdAt,
                domainParticipants
        );
    }

    public void addParticipant(String name) {
        participants.add(new ParticipantEntity(name, this));
    }

    public void updateFromDomain(Reservation reservation) {
        this.status = reservation.getStatus();
        this.reason = reservation.getReason();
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

    public Instant getStartTime() {
        return startTime;
    }

    public Instant getEndTime() {
        return endTime;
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

    public List<ParticipantEntity> getParticipants() {
        return List.copyOf(participants);
    }
}
