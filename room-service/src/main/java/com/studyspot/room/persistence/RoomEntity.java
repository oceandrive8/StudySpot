package com.studyspot.room.persistence;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "rooms")
public class RoomEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false)
    private int floor;

    @Column(nullable = false)
    private int capacity;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "open_from", nullable = false)
    private LocalTime openFrom;

    @Column(name = "open_to", nullable = false)
    private LocalTime openTo;

    @Version
    private long version;

    @OneToMany(mappedBy = "room", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<EquipmentEntity> equipment = new ArrayList<>();

    protected RoomEntity() {
    }

    public RoomEntity(String name, int floor, int capacity, boolean active, LocalTime openFrom, LocalTime openTo) {
        this.name = name;
        this.floor = floor;
        this.capacity = capacity;
        this.active = active;
        this.openFrom = openFrom;
        this.openTo = openTo;
    }

    public void addEquipment(EquipmentEntity item) {
        item.setRoom(this);
        equipment.add(item);
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getFloor() {
        return floor;
    }

    public void setFloor(int floor) {
        this.floor = floor;
    }

    public int getCapacity() {
        return capacity;
    }

    public void setCapacity(int capacity) {
        this.capacity = capacity;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalTime getOpenFrom() {
        return openFrom;
    }

    public void setOpenFrom(LocalTime openFrom) {
        this.openFrom = openFrom;
    }

    public LocalTime getOpenTo() {
        return openTo;
    }

    public void setOpenTo(LocalTime openTo) {
        this.openTo = openTo;
    }

    public long getVersion() {
        return version;
    }

    public List<EquipmentEntity> getEquipment() {
        return equipment;
    }
}
