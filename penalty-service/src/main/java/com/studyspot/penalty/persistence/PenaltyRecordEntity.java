package com.studyspot.penalty.persistence;

import com.studyspot.penalty.domain.PenaltyReason;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "penalty_records")
public class PenaltyRecordEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private PenaltyAccountEntity account;

    @Column(name = "user_id", insertable = false, updatable = false)
    private UUID userId;

    @Column(name = "reservation_id", nullable = false)
    private UUID reservationId;

    @Column(name = "source_event_id", nullable = false)
    private UUID sourceEventId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PenaltyReason reason;

    @Column(nullable = false)
    private int points;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    protected PenaltyRecordEntity() { }

    public PenaltyRecordEntity(UUID reservationId, UUID sourceEventId, PenaltyReason reason,
                               int points, Instant createdAt, Instant expiresAt) {
        this.reservationId = reservationId;
        this.sourceEventId = sourceEventId;
        this.reason = reason;
        this.points = points;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    void setAccount(PenaltyAccountEntity account) { this.account = account; }

    public Long getId() { return id; }
    public UUID getUserId() { return userId; }
    public UUID getReservationId() { return reservationId; }
    public UUID getSourceEventId() { return sourceEventId; }
    public PenaltyReason getReason() { return reason; }
    public int getPoints() { return points; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
}