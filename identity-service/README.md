# identity-service (A)

Registration, login (JWT), own profile, user and role administration.

## Run

From the repository root: `cp .env.example .env && docker compose up --build`.

From the IDE: start Postgres from Compose, then run `IdentityApplication` with profile `dev` and
`JWT_SECRET`, `IDENTITY_DB_PASSWORD` in the run configuration.

Port 8081. Swagger UI: http://localhost:8081/swagger-ui.html (also aggregated in the gateway).

## Endpoints

| Method and path | Who | Purpose |
|---|---|---|
| POST /api/v1/auth/register | public | Register a student (always STUDENT) |
| POST /api/v1/auth/login | public | Returns a JWT access token |
| GET /api/v1/users/me | any logged-in user | Own profile |
| GET /api/v1/users?role=&email=&active=&page=&size=&sort= | ADMIN | Paged, filtered search |
| GET /api/v1/users/{id} | ADMIN | One user |
| PATCH /api/v1/users/{id}/roles | ADMIN | Replace roles |
| PATCH /api/v1/users/{id}/deactivate | ADMIN | Deactivate an account |

## Errors

| Situation | Status |
|---|---|
| validation error, weak password | 400 |
| no / invalid / expired token, wrong email or password | 401 |
| wrong role, deactivated account at login | 403 |
| unknown user id | 404 |
| email already registered | 409 |
| empty role list, admin removes own ADMIN role or deactivates self | 422 |

All errors are RFC 7807 ProblemDetail.

## Demo users

| id | email | password | role |
|---|---|---|---|
| 1 | student1@studyspot.local | Student123 | STUDENT |
| 2 | librarian1@studyspot.local | Librarian123 | LIBRARIAN |
| 3 | admin1@studyspot.local | Admin123 | ADMIN |
| 4 | banned.student@studyspot.local | Banned123 | STUDENT (blocked in penalty-service) |

Passwords are hashed by pgcrypto inside `V2__seed_users.sql`; no hash is stored in Git.

## Tests

`mvn -pl identity-service -am verify` (Docker must be running for the Testcontainers test).

- `domain/`: PasswordPolicy, User rules (STUDENT on self-registration, deactivation, role changes)
- `application/AuthServiceTest`: registration and login with Mockito
- `web/`: @WebMvcTest with real JWTs, including 401 and 403
- `integration/`: PostgreSQL in Testcontainers, register -> login -> profile, seeded users
