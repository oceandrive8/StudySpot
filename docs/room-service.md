# room-service (C) in detail

Supplements section 6.3 of [architecture.md](architecture.md): domain rules, search, and the exact response contract used by reservation-service.

Entities: `Room (id, name, floor, capacity, active, openFrom, openTo)` 1..* `Equipment (id, room, type, quantity)`.

| Method and path | Who | Purpose |
|---|---|---|
| `POST /api/v1/rooms` | LIBRARIAN, ADMIN | Create a room (201 + Location) |
| `GET /api/v1/rooms/{id}` | any logged-in user | Room details, also used by reservation-service |
| `PUT /api/v1/rooms/{id}` | LIBRARIAN, ADMIN | Update details |
| `PATCH /api/v1/rooms/{id}/active` | LIBRARIAN, ADMIN | Activate or deactivate |
| `GET /api/v1/rooms` | any logged-in user | Paged search: `minCapacity`, `floor`, `equipmentType`, `active`, `page`, `size`, `sort` |
| `POST /api/v1/rooms/{id}/equipment` | LIBRARIAN, ADMIN | Add equipment |
| `DELETE /api/v1/rooms/{id}/equipment/{eid}` | LIBRARIAN, ADMIN | Remove equipment |

Domain rules (unit tested in `RoomTest`, `OpeningHoursTest`):

* capacity is at least 1;
* opening hours are valid (`openFrom` before `openTo`);
* one equipment entry per type per room; quantity at least 1;
* room names are unique, ignoring case (409);
* an inactive room cannot be booked: `GET /rooms/{id}` returns `active`, and reservation-service rejects the booking.

No N+1: a single room loads with an entity graph; the paged search runs one page query (plus count) and then
one query that loads the equipment of exactly those rooms.

Contract for reservation-service (`GET /api/v1/rooms/{id}`):

```json
{
  "id": 2, "name": "Room 1.02 Group", "floor": 1, "capacity": 6, "active": true,
  "openFrom": "08:00:00", "openTo": "22:00:00",
  "equipment": [{ "id": 1, "type": "WHITEBOARD", "quantity": 1 }]
}
```

Unknown id: `404` ProblemDetail. Room 8 in the seed data is inactive on purpose.
