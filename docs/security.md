# Security guide for every service

Owner: A. Read this before you secure your endpoints.

## 1. What you get for free

Add the `common` dependency and set `JWT_SECRET`. `StudySpotSecurityAutoConfiguration` then gives your service:

- JWT validation on every request (HS256, issuer `studyspot`, expiry, 30 s clock skew)
- roles from the token as `ROLE_STUDENT`, `ROLE_LIBRARIAN`, `ROLE_ADMIN`
- role hierarchy **ADMIN > LIBRARIAN > STUDENT**: `hasRole('STUDENT')` also lets librarians and admins in
- `@PreAuthorize` / `@PostAuthorize` switched on
- the `@authz` bean for ownership rules
- 401 and 403 as RFC 7807 ProblemDetail JSON
- a default filter chain: `/actuator/health/**`, `/actuator/info`, `/actuator/prometheus`, Swagger paths are open; everything else needs a token

You do **not** need your own `SecurityConfig` unless you want extra public paths. If you do, copy `identity-service/.../config/SecurityConfig.java` and change only the `authorizeHttpRequests` lines.

Configuration in your `application.yml`:

```yaml
studyspot:
  jwt:
    secret: ${JWT_SECRET:}
    issuer: studyspot
```

Your `pom.xml` needs: `common`, `spring-boot-starter-security`, `spring-boot-starter-oauth2-resource-server`.

## 2. Who is calling?

```java
@GetMapping("/my")
@PreAuthorize("hasRole('STUDENT')")
public List<ReservationResponse> my(@AuthenticationPrincipal Jwt jwt) {
    long userId = AuthenticatedUser.from(jwt).id();   // = "sub" claim
    ...
}
```

Never take the user id from the request body, a path variable or the `X-User-Id` header when it decides access. Take it from the JWT.

## 3. Role and ownership rules per service

Seeded users (ids are fixed, use them in your seeds):

| id | email | password | role |
|---|---|---|---|
| 1 | student1@studyspot.local | Student123 | STUDENT |
| 2 | librarian1@studyspot.local | Librarian123 | LIBRARIAN |
| 3 | admin1@studyspot.local | Admin123 | ADMIN |
| 4 | banned.student@studyspot.local | Banned123 | STUDENT (D seeds 3 active points for user 4) |

### reservation-service (B)

| Endpoint | Annotation |
|---|---|
| `POST /api/v1/reservations` | `@PreAuthorize("hasRole('STUDENT')")`, userId = caller from JWT |
| `GET /api/v1/reservations/{id}` | `@PostAuthorize("@authz.isOwnerOrStaff(authentication, returnObject.userId())")` |
| `GET /api/v1/reservations/my` | `@PreAuthorize("hasRole('STUDENT')")` |
| `GET /api/v1/reservations` | `@PreAuthorize("hasRole('LIBRARIAN')")` |
| `POST /api/v1/reservations/{id}/cancel` | check in the service after loading: `if (!authz.isOwnerOrStaff(auth, r.userId())) throw new AccessDeniedException(...)` |
| `PATCH /api/v1/reservations/{id}/no-show` | `@PreAuthorize("hasRole('LIBRARIAN')")` |
| `POST /api/v1/reservations/{id}/participants` | owner only: `authz.isSelf(auth, r.userId())` in the service |

For `@PostAuthorize`, the controller method must return the DTO (or `ResponseEntity`; then use `returnObject.body.userId()`).

Note on 404 vs 403 for someone else's reservation: we return 403. It is simpler to show in the demo, and reservation ids are not secret.

### room-service (C)

| Endpoint | Annotation |
|---|---|
| `GET /api/v1/rooms`, `GET /api/v1/rooms/{id}` | none (any logged-in user, default chain) |
| `POST`, `PUT`, `PATCH .../active`, equipment `POST`/`DELETE` | `@PreAuthorize("hasRole('LIBRARIAN')")` |

reservation-service calls `GET /api/v1/rooms/{id}` and must **forward the caller's `Authorization` header** in `RoomClient` (otherwise room-service answers 401). Example with RestClient:

```java
String auth = ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes())
        .getRequest().getHeader(HttpHeaders.AUTHORIZATION);
restClient.get().uri("/api/v1/rooms/{id}", id).header(HttpHeaders.AUTHORIZATION, auth)...
```

### penalty-service (D)

| Endpoint | Annotation |
|---|---|
| `GET /api/v1/penalties/me` | `@PreAuthorize("hasRole('STUDENT')")`, userId from JWT |
| `GET /api/v1/penalties/accounts/{userId}` | `@PreAuthorize("hasRole('LIBRARIAN')")` |
| `GET /api/v1/penalties/records` | `@PreAuthorize("hasRole('LIBRARIAN')")` |
| `POST /api/v1/penalties/accounts/{userId}/forgive` | `@PreAuthorize("hasRole('ADMIN')")` |
| `GET /api/v1/notifications/me` | `@PreAuthorize("hasRole('STUDENT')")` |
| `PATCH /api/v1/notifications/{id}/read` | owner check in the service: `authz.isSelf(auth, n.userId())` |

Kafka consumers run without a user; they do not go through Spring Security. The user id travels inside the event.

## 4. Testing your endpoints (401 / 403)

Copy the pattern from `identity-service/src/test/.../web/UserControllerTest.java`:

```java
@WebMvcTest(ReservationController.class)
@ActiveProfiles("test")          // application-test.yml in src/test/resources sets studyspot.jwt.secret
class ReservationControllerTest {
    @Autowired MockMvc mvc;
    @Autowired JwtService jwtService;     // comes from common automatically
    @MockitoBean ReservationService service;

    String bearer(long id, String role) {
        return "Bearer " + jwtService.issue(id, "u@x", List.of(role)).value();
    }

    @Test void noToken401() throws Exception {
        mvc.perform(get("/api/v1/reservations/my")).andExpect(status().isUnauthorized());
    }
    @Test void studentCannotSearchAll403() throws Exception {
        mvc.perform(get("/api/v1/reservations").header("Authorization", bearer(1, "STUDENT")))
           .andExpect(status().isForbidden());
    }
}
```

If you define your own `SecurityConfig`, add `@Import(SecurityConfig.class)` to the test.

## 5. Notes for C (platform)

- **Shared error handler in `common/error`:** do not catch `AccessDeniedException` or `AuthenticationException` in a catch-all `@ExceptionHandler(Exception.class)`. If you do, every 403 becomes 500. Either rethrow them or add a handler that returns 403 / 401.
- **CORS** is configured only in the gateway (`GatewaySecurityConfig`, origin from `FRONTEND_ORIGIN`). Do not add CORS in services or in `spring.cloud.gateway.globalcors` as well (duplicate headers break browsers).
- **Gateway and common:** the gateway's `common` dependency must keep the exclusions in `gateway/pom.xml` (spring-security-web / config / oauth2-resource-server). Otherwise Spring Boot turns on reactive Spring Security and asks for HTTP Basic on every route.
- **Correlation-id filter:** give it `Ordered.HIGHEST_PRECEDENCE`. `JwtAuthenticationFilter` runs at `HIGHEST_PRECEDENCE + 10`, so even 401 responses carry the correlation id.
- **Compose:** every service and the gateway need `JWT_SECRET: ${JWT_SECRET}`. identity-service needs `SPRING_PROFILES_ACTIVE: docker`, `IDENTITY_DB_USER`, `IDENTITY_DB_PASSWORD`.
- **init-db.sql:** the identity DB user must own `identity_db` (V2 runs `CREATE EXTENSION pgcrypto`, allowed for the database owner on PostgreSQL 13+).
- **Gateway route:** `Path=/api/v1/auth/**,/api/v1/users/**` to `http://identity-service:8081`.
