# ADR 2: Kafka for state changes, REST only for queries

* Status: accepted
* Owner: B (Integration lead)
* Date: December 2026

## Context

StudySpot has four services, each with its own database. A booking touches three of them: reservation-service owns the reservation, room-service knows whether the room exists and is active, and penalty-service knows whether the student is blocked. The requirements ask for one business process across 2–3 services with a compensating action, plus at least one synchronous call with a timeout and a circuit breaker.

If every step were a synchronous REST call, the booking would fail whenever any service was down, slow calls would add up, and a failure halfway would leave data in an unclear state with no distributed transaction to roll it back.

## Decision

1. **State changes travel as Kafka events.** reservation-service publishes `ReservationRequested`, `ReservationCancelled` and `ReservationNoShow` to `reservation-events`; penalty-service answers with `PenaltyCheckPassed` or `PenaltyCheckFailed` on `penalty-events`. A failed check is compensated by cancelling the reservation and publishing `ReservationCancelled`, not by a distributed transaction.
2. **The message key is `reservationId`**, so all events of one reservation stay in order in one partition.
3. **Events are sent after the database commit** (`@TransactionalEventListener(AFTER_COMMIT)`), so no event describes data that was rolled back.
4. **Every consumer retries** (3 attempts, exponential back-off) **and then publishes to `<topic>.DLT`.** Malformed messages go to the DLT at once.
5. **Consumers are idempotent by state**: a result for a reservation that is no longer `PENDING` is ignored and logged, so duplicates and late events change nothing.
6. **REST is used only for queries.** The single synchronous call is reservation-service → room-service `GET /api/v1/rooms/{id}`, because the answer is needed before the booking can be accepted. It has connect and read timeouts and a Resilience4j circuit breaker; the fallback rejects the booking with 503 and saves nothing.

## Consequences

Positive:

* penalty-service can be down while students book; reservations wait in `PENDING` and are confirmed when it comes back.
* Services do not call each other in chains; each owns its data and its failures.
* Every step leaves a record in Kafka, and failed messages are kept in the DLT for inspection.

Negative:

* The booking is eventually consistent: the client gets `201` with status `PENDING`, and `CONFIRMED` follows a moment later.
* The flow is harder to follow than one REST call; the correlation id in the `X-Correlation-Id` header ties the logs together.
* If Kafka is unavailable at the moment of commit, the event is lost. A transactional outbox would close this gap; it is listed as a bonus item and not built.
* Event classes are a shared contract in `common`; changing a field needs both owners.

## Alternatives considered

* **Synchronous REST for the penalty check.** Simpler, but couples the booking to penalty-service's availability and breaks the rule "REST only for queries".
* **Distributed transaction (2PC).** Not supported across Kafka and separate PostgreSQL databases in this stack, and blocks on the slowest participant.
* **Orchestrator service (saga coordinator).** Clearer for long flows, but one extra service for a two-step process; choreography with events is enough here.
