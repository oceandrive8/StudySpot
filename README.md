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

Run instructions, service URLs and demo users will be added here once the Docker Compose setup is ready.

```bash
cp .env.example .env
docker compose up --build
```

> Never commit `.env`. Only `.env.example` belongs in Git.
