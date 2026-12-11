package com.studyspot.penalty.persistence;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "penalty_accounts")
public class PenaltyAccountEntity {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "blocked_until")
    private Instant blockedUntil;

    @Version
    private Long version;

    @Column(name = "created_at", insertable = false, updatable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "account", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PenaltyRecordEntity> records = new ArrayList<>();

    protected PenaltyAccountEntity() { }

    public PenaltyAccountEntity(UUID userId) {
        this.userId = userId;
    }

    public void addRecord(PenaltyRecordEntity record) {
        record.setAccount(this);
        records.add(record);
    }

    public UUID getUserId() { return userId; }
    public Instant getBlockedUntil() { return blockedUntil; }
    public void setBlockedUntil(Instant blockedUntil) { this.blockedUntil = blockedUntil; }
    public Long getVersion() { return version; }
    public List<PenaltyRecordEntity> getRecords() { return records; }
}