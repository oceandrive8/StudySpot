# StudySpot

StudySpot is a backend system for booking study rooms in a university library or campus.

A student picks a room and a time range. The system checks the room and the student's penalty status, and the reservation is either confirmed or cancelled. Librarians mark no-shows, and repeated no-shows block a student from booking for a period.

## How it works

1. A student creates a reservation. It starts as `PENDING`.
2. The reservation service checks the room, then publishes an event to Kafka.
3. The penalty service checks whether the student is blocked.
4. If the student is allowed, the reservation becomes `CONFIRMED`. If not, it is `CANCELLED`.
5. If a student does not show up, a librarian marks a no-show. Three active penalty points block the student for 7 days.

## Services

| Service | Responsibility |
|---|---|
| gateway | Single entry point: routing, JWT check, correlation id |
| identity-service | Registration, login, users and roles |
| reservation-service | Reservations, overlap rule, compensation, no-show |
| room-service | Rooms, equipment, opening hours |
| penalty-service | Penalty points, blocking, notifications |

Each service has its own PostgreSQL database. State changes travel through Kafka, and the only REST call between services is a query from reservation-service to room-service.

## Roles

- **STUDENT**: search rooms, book, see and cancel own reservations
- **LIBRARIAN**: manage rooms, see all reservations, mark no-shows
- **ADMIN**: manage users and roles, forgive penalties

## Tech stack

Java 21, Spring Boot, Spring Cloud Gateway, PostgreSQL, Flyway, Apache Kafka, Resilience4j, JWT, Prometheus, Testcontainers, Docker Compose, Maven.

## Documentation

- [Architecture](docs/architecture.md): domain, context map, events, REST API, security
- [Team](TEAM.md): members, responsibilities, team rules, plan

## Getting started

### Requirements

* Docker Desktop (with Docker Compose v2)
* JDK 21 (only to build or run outside Docker; Maven comes with the wrapper `./mvnw`)

### Run everything (fresh clone)

```bash
cp .env.example .env          # Windows PowerShell: Copy-Item .env.example .env
docker compose up --build
```

No other manual step. Wait until `docker compose ps` shows every container as `healthy`.

| URL | What |
|---|---|
| http://localhost:8080 | API gateway, the only entry point for clients |
| http://localhost:8080/swagger-ui.html | Swagger UI of all services (drop-down at the top) |
| http://localhost:8080/actuator/health | Gateway health |
| http://localhost:9090 | Prometheus |
| localhost:5432 | PostgreSQL (`room_db`, `identity_db`, `reservation_db`, `penalty_db`) |
| localhost:29092 | Kafka for tools on the host |

Stop: `docker compose down`. Delete the databases too: `docker compose down -v`.

### Build and test

```bash
./mvnw verify                 # Windows: .\mvnw.cmd verify
```

This builds every module and runs unit, `@WebMvcTest` and Testcontainers tests. The Testcontainers tests
(`*IT`) need Docker running; without Docker they are skipped.

### Demo users

Created by identity-service (`V2__seed_users.sql`):

| Email | Password | Role | Note |
|---|---|---|---|
| student1 | (A fills in) | STUDENT | |
| librarian1 | (A fills in) | LIBRARIAN | |
| admin1 | (A fills in) | ADMIN | |
| banned.student | (A fills in) | STUDENT | 3 active penalty points: triggers the failure path |

### Token before identity-service exists (dev only)

```bash
java tools/DevToken.java LIBRARIAN      # reads JWT_SECRET from .env
```

Use it as `Authorization: Bearer <token>`.

### Demo requests

[http/studyspot.http](http/studyspot.http) runs the demo scenario through the gateway in the IntelliJ HTTP
Client (environment `local`).

### Circuit breaker demo

```bash
docker compose stop room-service     # booking now answers 503 "Room service unavailable"
docker compose start room-service    # booking works again
```

### Seed rooms (room-service)

| Id | Name | Floor | Capacity | Equipment | Active |
|---|---|---|---|---|---|
| 1 | Room 1.01 Quiet | 1 | 2 | | yes |
| 2 | Room 1.02 Group | 1 | 6 | whiteboard | yes |
| 3 | Room 1.03 Media | 1 | 4 | projector, 2 monitors | yes |
| 4 | Room 2.01 Seminar | 2 | 12 | projector, 2 whiteboards | yes |
| 5 | Room 2.02 Group | 2 | 6 | monitor, whiteboard | yes |
| 6 | Room 2.03 Quiet | 2 | 1 | | yes |
| 7 | Room 3.01 Project Lab | 3 | 8 | 4 computers, 4 monitors, projector | yes |
| 8 | Room 3.02 (renovation) | 3 | 4 | whiteboard | **no** |

### Repository layout

```
pom.xml                parent POM + BOM
common/                shared code: error/ (ProblemDetail), event/ (B), security/ (A)
gateway/               routes, CORS, correlation id, Swagger aggregation
identity-service/      A    reservation-service/   B
room-service/          C    penalty-service/       D
infra/                 init-db.sh (databases and users), prometheus.yml
docs/                  architecture.md, adr/, flow.md
http/                  demo request collection
tools/DevToken.java    dev-only JWT generator
docker-compose.yml, .env.example
```

### Adding a new service module (A, B, D)

1. Create the module folder (for example `reservation-service/`) with its `pom.xml`, using
   `room-service/pom.xml` as a template (parent `studyspot-parent`, depend on `common`).
2. Uncomment its `<module>` line in the root `pom.xml`.
3. Copy `room-service/Dockerfile`, replace `room-service` with the module name and the port.
4. Uncomment its block in `docker-compose.yml` and its `depends_on` line under `gateway`, and its job in
   `infra/prometheus.yml`.
5. The gateway route already exists (`gateway/src/main/resources/application.yml`).

| Service | Port | Database | DB user | Environment variables |
|---|---|---|---|---|
| gateway | 8080 | | | `*_SERVICE_URL`, `CORS_ALLOWED_ORIGIN`, `JWT_SECRET` |
| identity-service | 8081 | identity_db | identity_user | `IDENTITY_DB_URL/USER/PASSWORD`, `JWT_SECRET` |
| reservation-service | 8082 | reservation_db | reservation_user | `RESERVATION_DB_*`, `KAFKA_BOOTSTRAP_SERVERS`, `ROOM_SERVICE_URL`, `JWT_SECRET` |
| room-service | 8083 | room_db | room_user | `ROOM_DB_*`, `JWT_SECRET` |
| penalty-service | 8084 | penalty_db | penalty_user | `PENALTY_DB_*`, `KAFKA_BOOTSTRAP_SERVERS`, `JWT_SECRET` |

Shared error handling comes for free: any servlet service that depends on `common` returns RFC 7807
ProblemDetail errors. Throw `NotFoundException`, `ConflictException` or `BusinessRuleException`
from `com.studyspot.common.error`.

### Secrets

`.env` is git-ignored; only `.env.example` with placeholder values is committed. Database passwords and
`JWT_SECRET` reach the containers only through environment variables.
