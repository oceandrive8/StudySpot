package com.studyspot.reservation.persistence.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "reservation_participants")
public class ParticipantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, columnDefinition = "text")
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reservation_id", nullable = false)
    private ReservationEntity reservation;

    protected ParticipantEntity() {
    }

    public ParticipantEntity(String name, ReservationEntity reservation) {
        this.name = name;
        this.reservation = reservation;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public ReservationEntity getReservation() {
        return reservation;
    }
}
