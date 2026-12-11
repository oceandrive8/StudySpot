package com.studyspot.room.domain;

import com.studyspot.common.error.BusinessRuleException;
import com.studyspot.common.error.ConflictException;
import com.studyspot.common.error.NotFoundException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Room aggregate. All room rules live here and are unit tested:
 * <ul>
 *   <li>name is required (max 100 chars);</li>
 *   <li>capacity is at least 1;</li>
 *   <li>opening hours are valid ({@link OpeningHours});</li>
 *   <li>a room has at most one equipment entry per type;</li>
 *   <li>an inactive room cannot be booked ({@link #isBookableFor(int)}).</li>
 * </ul>
 * Plain Java: no JPA or Spring annotations (those live in the persistence layer).
 */
public class Room {

    public static final int MAX_NAME_LENGTH = 100;

    private final Long id;
    private String name;
    private int floor;
    private int capacity;
    private boolean active;
    private OpeningHours openingHours;
    private final List<Equipment> equipment;

    private Room(Long id, String name, int floor, int capacity, boolean active,
                 OpeningHours openingHours, List<Equipment> equipment) {
        this.id = id;
        this.active = active;
        this.equipment = new ArrayList<>(equipment);
        changeDetails(name, floor, capacity, openingHours);
    }

    /** A new room is active and has no id yet. */
    public static Room create(String name, int floor, int capacity, OpeningHours openingHours) {
        return new Room(null, name, floor, capacity, true, openingHours, List.of());
    }

    /** Rebuilds a room loaded from the database. */
    public static Room restore(Long id, String name, int floor, int capacity, boolean active,
                               OpeningHours openingHours, List<Equipment> equipment) {
        return new Room(id, name, floor, capacity, active, openingHours, equipment);
    }

    public void changeDetails(String name, int floor, int capacity, OpeningHours openingHours) {
        if (name == null || name.isBlank()) {
            throw new BusinessRuleException("Room name is required");
        }
        if (name.strip().length() > MAX_NAME_LENGTH) {
            throw new BusinessRuleException("Room name must be at most " + MAX_NAME_LENGTH + " characters");
        }
        if (capacity < 1) {
            throw new BusinessRuleException("Room capacity must be at least 1");
        }
        this.name = name.strip();
        this.floor = floor;
        this.capacity = capacity;
        this.openingHours = Objects.requireNonNull(openingHours, "openingHours");
    }

    public void activate() {
        this.active = true;
    }

    public void deactivate() {
        this.active = false;
    }

    public void setActive(boolean active) {
        if (active) {
            activate();
        } else {
            deactivate();
        }
    }

    public Equipment addEquipment(EquipmentType type, int quantity) {
        if (hasEquipment(type)) {
            throw new ConflictException("Room already has equipment of type " + type
                    + ", remove it first to change the quantity");
        }
        Equipment added = Equipment.newEquipment(type, quantity);
        equipment.add(added);
        return added;
    }

    public void removeEquipment(long equipmentId) {
        boolean removed = equipment.removeIf(e -> e.id() != null && e.id() == equipmentId);
        if (!removed) {
            throw new NotFoundException("Equipment " + equipmentId + " not found in room " + id);
        }
    }

    public boolean hasEquipment(EquipmentType type) {
        return equipment.stream().anyMatch(e -> e.type() == type);
    }

    /** The booking rule exposed to reservation-service: active and big enough. */
    public boolean isBookableFor(int people) {
        return active && people >= 1 && people <= capacity;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public int getFloor() {
        return floor;
    }

    public int getCapacity() {
        return capacity;
    }

    public boolean isActive() {
        return active;
    }

    public OpeningHours getOpeningHours() {
        return openingHours;
    }

    public List<Equipment> getEquipment() {
        return Collections.unmodifiableList(equipment);
    }
}
