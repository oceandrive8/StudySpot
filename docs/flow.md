# Business flow (B) in detail

Supplements sections 3–5 of [architecture.md](architecture.md) with the flow as implemented in reservation-service and penalty-service. Decision record: [ADR 2](adr/002-kafka-for-state-changes.md).

| Topic | Producer | Consumer | Key |
|---|---|---|---|
| `reservation-events` | reservation-service | penalty-service | `reservationId` |
| `penalty-events` | penalty-service | reservation-service | `reservationId` |
| `reservation-events.DLT` | penalty-service (error handler) | none, inspected manually | original key |
| `penalty-events.DLT` | reservation-service (error handler) | none, inspected manually | original key |

The key is `reservationId`, so every event of one reservation lands in the same partition and is read in order. The correlation id travels in the Kafka header `X-Correlation-Id`.

## 1. Success path

```mermaid
sequenceDiagram
    autonumber
    participant S as Student
    participant G as Gateway
    participant R as reservation-service
    participant Rm as room-service
    participant DB as reservation_db
    participant K as Kafka
    participant P as penalty-service

    S->>G: POST /api/v1/reservations (JWT)
    G->>R: forward (JWT, X-Correlation-Id)
    R->>Rm: GET /api/v1/rooms/{id} (timeouts, circuit breaker)
    Rm-->>R: 200 room (active, capacity)
    Note over R: outside the DB transaction
    R->>DB: BEGIN, 3-active limit, overlap check, INSERT PENDING, COMMIT
    R-->>S: 201 Created + Location
    R->>K: ReservationRequested (sent after commit)
    K->>P: ReservationRequested
    P->>P: student not blocked
    P->>K: PenaltyCheckPassed
    K->>R: PenaltyCheckPassed
    R->>DB: PENDING to CONFIRMED
```

`ReservationRequested` is sent by a `@TransactionalEventListener(AFTER_COMMIT)`: if the insert rolls back, no event leaves the service, and penalty-service never answers for a reservation that is not yet in the database.

## 2. Failure path (compensation)

```mermaid
sequenceDiagram
    autonumber
    participant R as reservation-service
    participant DB as reservation_db
    participant K as Kafka
    participant P as penalty-service

    R->>K: ReservationRequested
    K->>P: ReservationRequested
    P->>P: student is blocked
    P->>K: PenaltyCheckFailed (reason)
    K->>R: PenaltyCheckFailed
    R->>DB: PENDING to CANCELLED with reason
    R->>K: ReservationCancelled (after commit)
    K->>P: ReservationCancelled
    P->>P: store a notification
```

No distributed transaction: the compensating action is a status change plus an event. Demo: book as the seeded user `banned.student`, who already has 3 active penalty points.

## 3. room-service unavailable (circuit breaker)

```mermaid
sequenceDiagram
    autonumber
    participant S as Student
    participant R as reservation-service
    participant Rm as room-service

    S->>R: POST /api/v1/reservations
    alt room-service down, slow or breaker open
        R-xRm: GET /api/v1/rooms/{id}
        Note over R: timeout (connect 1 s, read 2 s), connection error or 5xx counts as a failure
        R-->>S: 503 ProblemDetail, no reservation saved
    else room unknown
        Rm-->>R: 404
        R-->>S: 404 (business answer, not a breaker failure)
    else room inactive
        Rm-->>R: 200 active=false
        R-->>S: 422
    end
```

Breaker `roomService`: count window of 10 calls, opens at 50 % failures after at least 5 calls, stays open 10 s, then lets 2 trial calls through. While it is open, requests fail at once with 503 instead of waiting for a timeout. Demo: `docker compose stop room-service`, book (503), book a few more times (immediate 503), `docker compose start room-service`, after about 10 s booking works again.

## 4. Cancel and no-show

```mermaid
sequenceDiagram
    autonumber
    participant U as Owner or librarian
    participant R as reservation-service
    participant K as Kafka
    participant P as penalty-service

    U->>R: POST /api/v1/reservations/{id}/cancel
    R->>R: active to CANCELLED
    R->>K: ReservationCancelled
    K->>P: store a notification

    U->>R: PATCH /api/v1/reservations/{id}/no-show (LIBRARIAN or ADMIN)
    R->>R: CONFIRMED and started, to NO_SHOW
    R->>K: ReservationNoShow
    K->>P: add 1 penalty point, block at 3 active points
```

## 5. Late, duplicate and broken events

| Case | What happens |
|---|---|
| `PenaltyCheckPassed` / `Failed` for a reservation that is no longer `PENDING` (already cancelled, or a duplicate) | ignored and logged, no DLT. Acting only on `PENDING` makes the consumer idempotent |
| Event for an unknown `reservationId` | handler throws, 3 attempts with back-off 0.5 s → 1 s → 2 s, then `penalty-events.DLT` |
| Malformed message (not valid JSON, unknown type) | `ErrorHandlingDeserializer` catches it, no retry, straight to the DLT with the original bytes |

```mermaid
sequenceDiagram
    autonumber
    participant X as Broken producer
    participant K as Kafka
    participant R as reservation-service
    participant D as penalty-events.DLT

    X->>K: penalty-events, key dlt-demo, value not JSON
    K->>R: record
    R->>R: deserialisation fails
    R->>D: original record, original key
```

Demo of the DLT, from the repository root:

```bash
docker compose exec kafka /opt/kafka/bin/kafka-console-producer.sh \
  --bootstrap-server localhost:9092 --topic penalty-events \
  --property parse.key=true --property key.separator=:
# type:  dlt-demo:{ this is not json      then Ctrl+D

docker compose exec kafka /opt/kafka/bin/kafka-console-consumer.sh \
  --bootstrap-server localhost:9092 --topic penalty-events.DLT \
  --from-beginning --property print.key=true
```

## 6. Event classes as implemented

The classes in `common/event` are shared by both services and carry `eventId` for idempotency:

| Event | Fields |
|---|---|
| `ReservationRequested` | eventId, reservationId, userId, roomId, startTime, endTime |
| `ReservationCancelled` | eventId, reservationId, userId, reason |
| `ReservationNoShow` | eventId, reservationId, userId |
| `PenaltyCheckPassed` | eventId, reservationId, userId |
| `PenaltyCheckFailed` | eventId, reservationId, userId, reason |

Difference from section 5.2 of `architecture.md`: `occurredAt`, `cancelledBy`, `markedBy` and `blockedUntil` are not in the classes yet. Both services use the same classes, so the flow works. Adding the fields is a change to `common` that both owners must approve.

## 7. Where it is tested

* reservation-service `ReservationKafkaFlowIT` (Testcontainers PostgreSQL + Kafka): event after commit, Passed → `CONFIRMED`, Failed → `CANCELLED` + `ReservationCancelled`, malformed message → `penalty-events.DLT`.
* penalty-service `ReservationFlowIT`, `DeadLetterIT`: Passed for a normal student, Failed for `banned.student`, DLT on its side.
* reservation-service `RoomGatewayTest`, `RoomClientHttpTest`: timeouts, 503 fallback, breaker opening.
