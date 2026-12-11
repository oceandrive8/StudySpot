package com.studyspot.room.application;

import java.time.LocalTime;

/** Input for creating or updating a room (independent of the web DTOs). */
public record RoomCommand(String name, int floor, int capacity, LocalTime openFrom, LocalTime openTo) {
}
