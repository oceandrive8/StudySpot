# StudySpot: System Architecture

> Status: Checkpoint 1 version. Owner: Almas (C). Field names, topics and paths in this file are the contract for all four services. Change them only through a pull request that every service owner approves.

## 1. Domain

### 1.1 Purpose

StudySpot is a backend system for booking study rooms in a university library or campus. A student picks a room and a time range. The system checks the room and the student's penalty status, and the reservation is either confirmed or cancelled. Librarians mark no-shows, and repeated no-shows block a student from booking for a period.

### 1.2 Actors and roles

| Role | What they can do |
|---|---|
| STUDENT | Register, log in, search rooms, book a room, see and cancel their own reservations, see their own penalties and notifications |
| LIBRARIAN | Everything a student can, plus: manage rooms and equipment, see all reservations, cancel any reservation, mark no-shows, see any student's penalty account |
| ADMIN | Everything a librarian can, plus: manage users and roles, forgive penalties |

Roles are cumulative (ADMIN > LIBRARIAN > STUDENT). In code this is a Spring Security role hierarchy, so "own data" endpoints such as `/reservations/my` and `/penalties/me` work for all three roles. Self-registration always creates a STUDENT.

### 1.3 Business rules

1. A reservation has a room, a start and an end time (TimeRange).
2. TimeRange: end after start, minimum 30 minutes, maximum 2 hours.
3. The room must exist, be active, and have enough capacity.
4. **Active** reservation means status PENDING or CONFIRMED. Two active reservations of the same room must not overlap.
5. A student can have at most 3 active reservations.
6. A new reservation starts as PENDING. After `PenaltyCheckPassed` it becomes CONFIRMED. After `PenaltyCheckFailed` it becomes CANCELLED with a reason (compensation).
7. Cancel: allowed for the owner, LIBRARIAN or ADMIN, only while the reservation is PENDING or CONFIRMED.
8. No-show: only a LIBRARIAN or ADMIN, only on a CONFIRMED reservation, and only after its start time.
9. A no-show adds 1 penalty point. A point is active for 30 days (`expiresAt`).
10. When a student reaches 3 active points, the account is blocked for 7 days (`blockedUntil`). A blocked student fails the penalty check until `blockedUntil` passes.
11. A deactivated user cannot log in.

### 1.4 Reservation status lifecycle

```mermaid
stateDiagram-v2
    [*] --> PENDING
    PENDING --> CONFIRMED: PenaltyCheckPassed
    PENDING --> CANCELLED: PenaltyCheckFailed / cancel
    CONFIRMED --> CANCELLED: cancel
    CONFIRMED --> NO_SHOW: librarian marks no-show
    CANCELLED --> [*]
    NO_SHOW --> [*]
```

Only PENDING can become CONFIRMED. NO_SHOW is reachable only from CONFIRMED. CANCELLED and NO_SHOW are final.

## 2. Architecture

```
Client --> API Gateway (Spring Cloud Gateway, JWT check, correlation id)
              |-- identity-service     (A)  PostgreSQL: identity_db
              |-- reservation-service  (B)  PostgreSQL: reservation_db
              |-- room-service         (C)  PostgreSQL: room_db
              '-- penalty-service      (D)  PostgreSQL: penalty_db

reservation-service --REST (circuit breaker)--> room-service
reservation-service <--Kafka--> penalty-service
Prometheus scrapes all services
```

### 2.1 Rules that never change

- Each service has its own database and its own Flyway migrations. No service reads another service's tables.
- Clients call only the gateway.
- State changes travel as Kafka events. Only queries use REST between services.
- Shared code lives only in `common` (error format, event classes, security utilities). No domain logic there.
- Each service is layered: `web`, `application`, `domain`, `persistence`.

### 2.2 Context map

```mermaid
flowchart TD
    Client[Client]
    Gateway[API Gateway]

    Identity[identity-service]
    Reservation[reservation-service]
    Room[room-service]
    Penalty[penalty-service]

    IdentityDB[(identity_db)]
    ReservationDB[(reservation_db)]
    RoomDB[(room_db)]
    PenaltyDB[(penalty_db)]

    Kafka[[Apache Kafka]]
    Prometheus[Prometheus]

    Client --> Gateway
    Gateway --> Identity
    Gateway --> Reservation
    Gateway --> Room
    Gateway --> Penalty

    Identity --> IdentityDB
    Reservation --> ReservationDB
    Room --> RoomDB
    Penalty --> PenaltyDB

    Reservation -->|"REST GET /rooms/{id} (circuit breaker)"| Room
    Reservation -->|reservation-events| Kafka
    Kafka -->|penalty-events| Reservation
    Penalty -->|penalty-events| Kafka
    Kafka -->|reservation-events| Penalty

    Prometheus -.-> Identity
    Prometheus -.-> Reservation
    Prometheus -.-> Room
    Prometheus -.-> Penalty
```

### 2.3 Services

| Service | Owner | Database | Responsibility |
|---|---|---|---|
| gateway | C (routes), A (auth filter) | none | Routing, JWT check, CORS, correlation id, aggregated Swagger UI |
| identity-service | A | identity_db | Registration, login, users, roles, JWT issuing |
| reservation-service | B | reservation_db | Reservation lifecycle, overlap rule, compensation, no-show |
| room-service | C | room_db | Rooms, equipment, opening hours |
| penalty-service | D | penalty_db | Penalty accounts, points, blocking, notification log |
| common | C (error), B (event), A (security) | none | Shared code only |

## 3. Synchronous REST between services

There is exactly one service-to-service REST call, and it is a query.

| Caller | Call | Purpose |
|---|---|---|
| reservation-service | `GET /api/v1/rooms/{id}` on room-service | Confirm the room exists, is active, and has enough capacity (and, optionally, that the TimeRange is inside opening hours) |

Details:

- `RoomClient` uses connect and read timeouts and a Resilience4j circuit breaker.
- The user's JWT is forwarded in the `Authorization` header, because the endpoint requires a logged-in user.
- A `404` (room not found) and a `400` are business answers. They are **not** counted as circuit-breaker failures (`ignoreExceptions`).
- **Fallback:** if room-service is down or the circuit is open, reservation-service rejects the booking with HTTP `503` and a ProblemDetail ("Room service unavailable, try again later"). It must **not** create a PENDING reservation it cannot verify.

## 4. Business process

### 4.1 Success path

1. Student calls `POST /api/v1/reservations` through the gateway.
2. reservation-service calls room-service `GET /api/v1/rooms/{id}` and checks the room.
3. reservation-service validates TimeRange, the 3-active-reservations limit and the overlap rule, saves the reservation as PENDING, and publishes `ReservationRequested`.
4. penalty-service consumes it, checks whether the student is blocked, and publishes `PenaltyCheckPassed`.
5. reservation-service consumes it and sets the reservation to CONFIRMED.
6. penalty-service stores a notification for the student ("Your reservation request was accepted").

### 4.2 Failure path (compensation)

1. penalty-service finds the student blocked and publishes `PenaltyCheckFailed` (with a reason).
2. reservation-service sets the reservation to CANCELLED with that reason and publishes `ReservationCancelled`.
3. penalty-service consumes `ReservationCancelled` and stores a notification.

Compensation is a pure status change inside reservation-service. It needs no REST call, so it works even when room-service is down.

For the live demo the seeded user `banned.student` already has 3 active points, so this path can be triggered on demand.

### 4.3 No-show path

1. A librarian calls `PATCH /api/v1/reservations/{id}/no-show`.
2. reservation-service sets the status to NO_SHOW and publishes `ReservationNoShow`.
3. penalty-service adds a record with 1 point. At 3 active points it sets `blockedUntil` to now + 7 days.

### 4.4 Sequence diagram

```mermaid
sequenceDiagram
    participant S as Student
    participant G as Gateway
    participant R as reservation-service
    participant Rm as room-service
    participant K as Kafka
    participant P as penalty-service

    S->>G: POST /api/v1/reservations
    G->>R: forward (JWT, correlation id)
    R->>Rm: GET /api/v1/rooms/{id}

    alt room-service down or circuit open
        Rm--xR: timeout / error
        R-->>S: 503 ProblemDetail (no reservation created)
    else room missing or inactive
        Rm-->>R: 404 / active=false
        R-->>S: 404 or 422 ProblemDetail
    else room ok
        Rm-->>R: room details
        R->>R: validate rules, save PENDING
        R-->>S: 201 Created (Location)
        R->>K: ReservationRequested
        K->>P: ReservationRequested
        P->>P: check blocked status

        alt student not blocked
            P->>K: PenaltyCheckPassed
            K->>R: PenaltyCheckPassed
            R->>R: PENDING to CONFIRMED
        else student blocked
            P->>K: PenaltyCheckFailed
            K->>R: PenaltyCheckFailed
            R->>R: PENDING to CANCELLED (reason)
            R->>K: ReservationCancelled
            K->>P: ReservationCancelled (notification)
        end
    end
```

### 4.5 Concurrency and double booking

`@Version` detects two updates to the **same row**. Two students inserting two new reservations for the same slot create two different rows, so `@Version` alone does not prevent double booking. StudySpot uses two layers:

1. **PostgreSQL exclusion constraint** in `reservation_db` (Flyway V1, needs the `btree_gist` extension):

   ```sql
   CREATE EXTENSION IF NOT EXISTS btree_gist;
   ALTER TABLE reservation
     ADD CONSTRAINT no_overlapping_active_reservations
     EXCLUDE USING gist (
       room_id WITH =,
       tstzrange(start_time, end_time) WITH &&
     ) WHERE (status IN ('PENDING', 'CONFIRMED'));
   ```

   The loser of a race gets a constraint violation, which the service maps to `409 Conflict`. The overlap check in the domain layer stays as a fast pre-check with a friendly message.
2. **`@Version`** on `ReservationEntity` protects state changes (for example a cancel racing with a confirm). The loser gets `409`.

Both are covered by a concurrency test.

### 4.6 Late and duplicate events

- `PenaltyCheckPassed` for a reservation that is no longer PENDING (for example already cancelled) is **ignored and logged**. It does not go to the dead-letter topic.
- Consumers are idempotent: processing the same `eventId` twice has no extra effect.
- Only an event that cannot be processed (malformed, or a failure that persists after retries) goes to the DLT.

## 5. Kafka design

### 5.1 Topics

| Topic | Events | Message key | Producer | Consumer |
|---|---|---|---|---|
| `reservation-events` | ReservationRequested, ReservationCancelled, ReservationNoShow | `reservationId` | reservation-service | penalty-service |
| `penalty-events` | PenaltyCheckPassed, PenaltyCheckFailed | `reservationId` | penalty-service | reservation-service |
| `reservation-events.DLT` | failed messages from `reservation-events` | original key | penalty-service | none (inspected manually) |
| `penalty-events.DLT` | failed messages from `penalty-events` | original key | reservation-service | none (inspected manually) |

The key is `reservationId`, so all events of one reservation stay in order inside one partition.

Every consumer has a retry policy (a few attempts with back-off) and then publishes to its dead-letter topic.

### 5.2 Event contracts

Event classes live in `common/event` (owner: B). Every event has `eventId` (UUID) and `occurredAt` (ISO-8601 UTC). The `correlationId` travels as a **Kafka header** named `X-Correlation-Id`, not in the payload.

| Event | Fields |
|---|---|
| `ReservationRequested` | eventId, occurredAt, reservationId, userId, roomId, startTime, endTime |
| `ReservationCancelled` | eventId, occurredAt, reservationId, userId, roomId, reason, cancelledBy (userId or `SYSTEM`) |
| `ReservationNoShow` | eventId, occurredAt, reservationId, userId, roomId, markedBy |
| `PenaltyCheckPassed` | eventId, occurredAt, reservationId, userId |
| `PenaltyCheckFailed` | eventId, occurredAt, reservationId, userId, reason, blockedUntil |

Naming is fixed across the system: `userId` (not studentId), `startTime` / `endTime` (not startAt / endAt).

### 5.3 What each service does with events

| Service | Consumes | Action |
|---|---|---|
| penalty-service | `ReservationRequested` | Check the account, publish `PenaltyCheckPassed` or `PenaltyCheckFailed`, store a notification |
| penalty-service | `ReservationNoShow` | Add a record with 1 point; block for 7 days at 3 active points |
| penalty-service | `ReservationCancelled` | Store a notification |
| reservation-service | `PenaltyCheckPassed` | PENDING to CONFIRMED (ignore if not PENDING) |
| reservation-service | `PenaltyCheckFailed` | PENDING to CANCELLED with reason, publish `ReservationCancelled` |

### 5.4 Reliability

- Retry plus dead-letter topic for every consumer (required).
- Idempotent consumers keyed by `eventId` (bonus).
- Transactional outbox for publishing (bonus, if time allows).
- A demo step sends a malformed event and shows it landing in the DLT.

## 6. REST API

All client calls go through the gateway and use the prefix `/api/v1`. The full, always-current list is in the aggregated Swagger UI at the gateway. Errors use RFC 7807 `ProblemDetail`.

### 6.1 identity-service (A)

| Method and path | Who | Purpose |
|---|---|---|
| `POST /api/v1/auth/register` | public | Register a student (always STUDENT) |
| `POST /api/v1/auth/login` | public | Returns a JWT access token |
| `GET /api/v1/users/me` | any logged-in user | Own profile |
| `GET /api/v1/users` | ADMIN | Paged search by role, email part, active flag |
| `GET /api/v1/users/{id}` | ADMIN | One user |
| `PATCH /api/v1/users/{id}/roles` | ADMIN | Grant or change roles |
| `PATCH /api/v1/users/{id}/deactivate` | ADMIN | Deactivate an account |

### 6.2 reservation-service (B)

| Method and path | Who | Purpose |
|---|---|---|
| `POST /api/v1/reservations` | any logged-in user | Create reservation (201 with Location) |
| `GET /api/v1/reservations/{id}` | owner, LIBRARIAN, ADMIN | One reservation |
| `GET /api/v1/reservations/my` | any logged-in user | Own reservations |
| `GET /api/v1/reservations` | LIBRARIAN, ADMIN | Paged search by room, date range, status, user |
| `POST /api/v1/reservations/{id}/cancel` | owner, LIBRARIAN, ADMIN | Cancel (publishes `ReservationCancelled`) |
| `PATCH /api/v1/reservations/{id}/no-show` | LIBRARIAN, ADMIN | Mark no-show (publishes `ReservationNoShow`) |
| `POST /api/v1/reservations/{id}/participants` | owner | Add a group member |

### 6.3 room-service (C)

| Method and path | Who | Purpose |
|---|---|---|
| `POST /api/v1/rooms` | LIBRARIAN, ADMIN | Create room |
| `GET /api/v1/rooms/{id}` | any logged-in user | Room details (also called by reservation-service) |
| `PUT /api/v1/rooms/{id}` | LIBRARIAN, ADMIN | Update room |
| `PATCH /api/v1/rooms/{id}/active` | LIBRARIAN, ADMIN | Activate or deactivate |
| `GET /api/v1/rooms` | any logged-in user | Paged search by capacity, floor, equipment type, active |
| `POST /api/v1/rooms/{id}/equipment` | LIBRARIAN, ADMIN | Add equipment |
| `DELETE /api/v1/rooms/{id}/equipment/{eid}` | LIBRARIAN, ADMIN | Remove equipment |

### 6.4 penalty-service (D)

| Method and path | Who | Purpose |
|---|---|---|
| `GET /api/v1/penalties/me` | any logged-in user | Own account and points |
| `GET /api/v1/penalties/accounts/{userId}` | LIBRARIAN, ADMIN | Any student's account |
| `GET /api/v1/penalties/records` | LIBRARIAN, ADMIN | Paged search by user, date range, reason |
| `POST /api/v1/penalties/accounts/{userId}/forgive` | ADMIN | Remove active points |
| `GET /api/v1/notifications/me` | any logged-in user | Own notifications (paged) |
| `PATCH /api/v1/notifications/{id}/read` | owner | Mark as read |

## 7. Security

- **JWT, HS256.** Signed with a key from the environment variable `JWT_SECRET`. Claims: `sub`, `email`, `roles`, `exp`. Tokens are short-lived (for example 30 to 60 minutes), because deactivating a user or changing roles takes effect only when the token expires. ADR 1 records this.
- **Gateway** rejects missing or invalid tokens (401) before routing and forwards the token downstream.
- **Every service** is also a resource server: it validates the JWT itself and applies `@PreAuthorize`. It does not trust the network.
- **Roles:** ADMIN > LIBRARIAN > STUDENT (role hierarchy).
- **Ownership rule:** a student sees and cancels only their own reservations (and sees only their own penalties and notifications). Reading another user's reservation returns 403 for students.
- **Passwords:** BCrypt. Strength rule: minimum length and at least one digit.
- **CORS:** one named front-end origin.
- **Secrets:** never in Git. `.env` is in `.gitignore`; only `.env.example` is committed.

### 7.1 Access matrix (summary)

| Action | STUDENT | LIBRARIAN | ADMIN |
|---|---|---|---|
| Register, log in, own profile | yes | yes | yes |
| Search rooms, see room | yes | yes | yes |
| Create room, edit room, equipment | no | yes | yes |
| Create reservation | yes | yes | yes |
| See and cancel own reservation | yes | yes | yes |
| See or cancel any reservation | no | yes | yes |
| Mark no-show | no | yes | yes |
| See own penalties and notifications | yes | yes | yes |
| See any student's penalty account | no | yes | yes |
| Manage users and roles | no | no | yes |
| Forgive penalties | no | no | yes |

## 8. Cross-cutting concerns

- **Error format.** One shared `@RestControllerAdvice` in `common/error` returns RFC 7807 `ProblemDetail`. Mapping: validation 400, unauthenticated 401, forbidden 403, not found 404, conflict 409, room-service down 503.
- **Correlation id.** The gateway creates `X-Correlation-Id` if missing. Services copy it into the logging context (MDC) and into outgoing REST calls and Kafka headers, so one request can be followed across async steps.
- **Logging.** Structured logs that include the correlation id. One shared logging config reused by every service (owner: D).
- **Observability.** Actuator health with liveness and readiness groups (including the database). Micrometer metrics scraped by Prometheus (`infra/prometheus.yml`). At least one business metric, for example `reservations_created_total` and `penalties_issued_total`.
- **Database migrations.** Flyway in every service: V1 tables, V2 seed data.
- **Containers.** Multi-stage Dockerfile per service. One `docker-compose.yml` starts the gateway, 4 services, 4 databases, Kafka and Prometheus, with health checks and `depends_on: condition: service_healthy`.

## 9. Data ownership

| Service | Database | Main data |
|---|---|---|
| identity-service | identity_db | User, UserRole |
| reservation-service | reservation_db | Reservation, ReservationParticipant |
| room-service | room_db | Room, Equipment |
| penalty-service | penalty_db | PenaltyAccount, PenaltyRecord, Notification |

No service reads or writes another service's tables. Services refer to users by `userId` only, with no foreign keys across databases.

## 10. Demo data

| User | Role | Purpose |
|---|---|---|
| `student1` | STUDENT | Normal success path |
| `librarian1` | LIBRARIAN | Mark no-shows, manage rooms |
| `admin1` | ADMIN | Manage users, forgive penalties |
| `banned.student` | STUDENT | Already has 3 active points, so the failure path can be triggered on demand |

Passwords are documented in `README.md`.

Cross-service seed rule: identity-service and penalty-service must use the **same fixed UUID** for `banned.student`. The seeded penalty account uses a far-future `blockedUntil` and far-future `expiresAt` on its points, so the demo still works on the defence day. Fixed UUIDs for all demo users are listed in `README.md`.

## 11. Architecture decisions

| ADR | Decision | Owner |
|---|---|---|
| ADR 1 | JWT with HS256, short-lived tokens | A |
| ADR 2 | Kafka for state changes, REST only for queries | B |

Other decisions in short:

- **Microservices**, one per bounded context, one database per service.
- **Exclusion constraint** for double booking, `@Version` for state-change races.
- **Circuit breaker** on the single REST call, with a 503 fallback.
- **Compensation** by status change and event, with no distributed transaction.

## 12. Glossary

| Term | Meaning |
|---|---|
| Reservation | A student's booking of one room for one time range |
| Active reservation | A reservation in status PENDING or CONFIRMED |
| TimeRange | Start and end of a booking; 30 minutes to 2 hours |
| No-show | The student did not appear; marked by a librarian |
| Penalty point | One unit added after a no-show; expires after 30 days |
| Block | A period (7 days) when a student with 3 active points cannot book |
| Compensation | The cancellation of a reservation after the penalty check fails |
| DLT | Dead-letter topic: where messages go after retries are exhausted |
| Correlation id | An id created at the gateway that follows one request through all services and events |