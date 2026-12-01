# StudySpot: Team

## Project overview

**StudySpot** is a backend system for booking study rooms in a university library or campus. A student picks a room and a time range; the system checks the room and the student's penalty status, and the reservation is confirmed or cancelled. Librarians mark no-shows, and repeated no-shows block a student from booking for a period.

The system is four Spring Boot services behind an API Gateway. Services talk to each other through Kafka (state changes) and one REST query (reservation-service asks room-service about a room). Full design: [docs/architecture.md](docs/architecture.md).

## Members and responsibilities

| Role | Member | Owns the service | Owns the cross-cutting area |
|---|---|---|---|
| A: Security lead | Kamila | identity-service | JWT, gateway auth filter, role rules and ownership rules in every service |
| B: Integration lead | Amire | reservation-service | Kafka topics, event contracts, business flow, compensation, dead-letter handling |
| C: Platform lead | Almas | room-service | Maven parent, `common` skeleton, gateway routes, Dockerfiles, Docker Compose, `init-db.sql` |
| D: Quality lead | Ayala | penalty-service | Testcontainers base classes, Actuator, Prometheus metrics, logging format |

### Deliverables per member

**Kamila (A)**
- identity-service: registration, login, users, roles.
- JWT utilities in `common/security`, gateway auth filter, `@PreAuthorize` and ownership rules across services (with B).
- ADR 1 (JWT with HS256), security slides, security part of the demo.

**Amire (B)**
- reservation-service: reservations, overlap rule, exclusion constraint, `@Version`, `RoomClient` with circuit breaker.
- Event classes in `common/event`, topics, retry and dead-letter handling, compensation.
- `docs/flow.md` (sequence diagrams), ADR 2 (Kafka for state changes), demo of success path, failure path and DLT.

**Almas (C)**
- room-service: rooms, equipment, opening hours.
- Parent POM and BOM, `common` skeleton with the shared error handler, gateway routes, correlation-id filter, Swagger aggregation.
- Dockerfiles, `docker-compose.yml`, `.env.example`, `infra/init-db.sql`.
- `docs/architecture.md`, `README.md`, request collection in `http/`, `docker compose up` demo.

**Ayala (D)**
- penalty-service: penalty accounts, points, blocking rule, notifications.
- Testcontainers base classes and `@WebMvcTest` template (ready by Day 5), shared test utilities.
- Actuator health groups, Micrometer and `infra/prometheus.yml`, at least one business metric, correlation-id logging format.
- Test report, testing slides, observability part of the demo.

## Team rules

- Each member writes at least **80%** of their own service.
- Each member reviews at least **one PR of every other member**.
- Work happens on **feature branches**. `main` is protected. Merging needs **at least one approval**.
- **Review order:** A and D review B's pull requests first (B has the heaviest load).
- **No secrets in Git.** `.env` is in `.gitignore` from the first commit. Only `.env.example` is committed.
- Contracts (event fields, topic names, REST paths) are defined in `docs/architecture.md`. Change them only through a PR that all service owners approve.
- Reused code from a member's earlier SIS project (security config, error handler, Dockerfile) must be **marked in the commit message**.
- Every member must be able to explain and change their own service live.

## Shared responsibilities

All members:
- Follow the agreed architecture and its rules (own database, REST only for queries, Kafka for state changes, shared code only in `common`).
- Write unit tests, `@WebMvcTest` (with 401 and 403 cases) and integration tests for their own service.
- Keep `mvn verify` green on their branch before asking for review.
- Keep `TEAM.md` and their own docs up to date.

## Documents and who writes them

| Document | Owner |
|---|---|
| `TEAM.md` | all |
| `docs/architecture.md` | C |
| `docs/flow.md` | B |
| `docs/adr/001-jwt-hs256.md` | A |
| `docs/adr/002-kafka-for-state-changes.md` | B |
| `README.md` (run instructions, URLs, demo users) | C |
| Test report and testing slides | D |
| Security slides | A |

## Plan and checkpoints

| Days | Focus |
|---|---|
| 1 to 2 | Team file, architecture draft, event field list, parent POM, modules, Compose with PostgreSQL and Kafka, test setup plan |
| 3 to 7 | Login and token validation first (A, by Day 3 to 4), then each service's entities, endpoints and consumers. Walking skeleton by Day 2 to 3 (C). Test base classes by Day 5 (D) |
| 8 to 11 | Security and ownership across services, compensation, DLT, circuit breaker, concurrency test, metrics, Swagger aggregation, Compose health checks |
| 12 to 13 | Docs, ADRs, slides, README, fresh-clone rehearsal, defect fixing |
| 14 | Code freeze: tag `v1.0.0` after `mvn verify` passes |

| Checkpoint | When | What must be true |
|---|---|---|
| 1 | Day 3 | `TEAM.md`, domain, context map, list of events and REST calls (this repository's docs) |
| 2 | Day 7 | All services and the gateway start in Compose, login works, one event flows end to end |
| 3 | Day 14 | `v1.0.0` tagged and pushed, `mvn verify` passes |

## Risks

- The Kafka flow not running end to end limits the communication score. Agree on event fields early and test the flow by Day 7.
- A secret in Git history costs points. Use `.env` from the first commit.
- A member who cannot explain their own service gets a lower factor. Everyone must be able to explain and change their own code live.

## Technology stack

| Area | Choice |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 3.x (exact version pinned in the parent POM) |
| Gateway | Spring Cloud Gateway |
| Database | PostgreSQL, one database per service |
| Migrations | Flyway |
| Messaging | Apache Kafka (retry and dead-letter topics) |
| Resilience | Resilience4j circuit breaker |
| Security | Spring Security, JWT (HS256), BCrypt |
| Observability | Spring Boot Actuator, Micrometer, Prometheus |
| API docs | Swagger / OpenAPI, aggregated at the gateway |
| Testing | JUnit 5, Mockito, `@WebMvcTest`, Testcontainers (PostgreSQL and Kafka) |
| Build | Maven (parent POM with BOM, multi-module) |
| Delivery | Docker (multi-stage), Docker Compose |
| Version control | Git and GitHub, protected `main` |