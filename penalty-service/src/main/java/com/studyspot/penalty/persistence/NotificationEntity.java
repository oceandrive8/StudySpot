package com.studyspot.penalty.persistence;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notifications")
public class NotificationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "reservation_id")
    private UUID reservationId;

    @Column(name = "source_event_id")
    private UUID sourceEventId;

    @Column(nullable = false, length = 40)
    private String type;

    @Column(nullable = false, length = 500)
    private String message;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "read_at")
    private Instant readAt;

    protected NotificationEntity() { }

    public NotificationEntity(UUID userId, UUID reservationId, UUID sourceEventId,
                              String type, String message, Instant createdAt) {
        this.userId = userId;
        this.reservationId = reservationId;
        this.sourceEventId = sourceEventId;
        this.type = type;
        this.message = message;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public UUID getReservationId() { return reservationId; }
    public UUID getSourceEventId() { return sourceEventId; }
    public String getType() { return type; }
    public String getMessage() { return message; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getReadAt() { return readAt; }
    public void markRead(Instant now) { if (readAt == null) readAt = now; }
}