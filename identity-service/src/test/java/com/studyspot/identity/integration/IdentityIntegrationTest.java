
package com.studyspot.identity.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.studyspot.identity.domain.Role;
import com.studyspot.identity.web.dto.TokenResponse;
import com.studyspot.identity.web.dto.UserResponse;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
@Testcontainers
class IdentityIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private RestTestClient rest;

    private String login(String email, String password) {
        TokenResponse response = rest.post()
                .uri("/api/v1/auth/login")
                .body(Map.of("email", email, "password", password))
                .exchange()
                .expectStatus().isOk()
                .expectBody(TokenResponse.class)
                .returnResult()
                .getResponseBody();

        assertThat(response).isNotNull();
        return response.accessToken();
    }

    private RestTestClient.ResponseSpec getWithToken(
            String path, String token) {

        return rest.get()
                .uri(path)
                .headers(headers -> {
                    if (token != null) {
                        headers.setBearerAuth(token);
                    }
                })
                .exchange();
    }

    @Test
    void registerLoginAndFetchOwnProfile() {
        UserResponse registered = rest.post()
                .uri("/api/v1/auth/register")
                .body(Map.of(
                        "email", "Fresh.Student@StudySpot.local",
                        "fullName", "Fresh Student",
                        "password", "Fresh1234"))
                .exchange()
                .expectStatus().isCreated()
                .expectHeader().exists("Location")
                .expectBody(UserResponse.class)
                .returnResult()
                .getResponseBody();

        assertThat(registered).isNotNull();
        assertThat(registered.id()).isNotNull();

        String token = login(
                "fresh.student@studyspot.local", "Fresh1234");

        getWithToken("/api/v1/users/me", token)
                .expectStatus().isOk()
                .expectBody(UserResponse.class)
                .value(me -> {
                    assertThat(me.email())
                            .isEqualTo("fresh.student@studyspot.local");
                    assertThat(me.roles())
                            .containsExactly(Role.STUDENT);
                });
    }

    @Test
    void registeringTheSameEmailTwiceGives409() {
        Map<String, String> body = Map.of(
                "email", "twice@studyspot.local",
                "fullName", "Twice",
                "password", "Twice1234");

        rest.post()
                .uri("/api/v1/auth/register")
                .body(body)
                .exchange()
                .expectStatus().isCreated()
                .expectBody();

        rest.post()
                .uri("/api/v1/auth/register")
                .body(body)
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody();
    }

    @Test
    void seededAdminCanSearchButSeededStudentCannot() {
        String admin = login("admin1@studyspot.local", "Admin123");
        String student = login("student1@studyspot.local", "Student123");

        getWithToken(
                "/api/v1/users?role=STUDENT&size=10", admin)
                .expectStatus().isOk()
                .expectBody(String.class)
                .value(body -> assertThat(body)
                        .contains(
                                "student1@studyspot.local",
                                "banned.student@studyspot.local"));

        getWithToken("/api/v1/users", student)
                .expectStatus().isForbidden()
                .expectBody();
    }

    @Test
    void protectedEndpointWithoutTokenGives401() {
        getWithToken("/api/v1/users/me", null)
                .expectStatus().isUnauthorized()
                .expectBody();
    }

    @Test
    void wrongPasswordGives401() {
        rest.post()
                .uri("/api/v1/auth/login")
                .body(Map.of(
                        "email", "student1@studyspot.local",
                        "password", "Wrong1234"))
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody();
    }
}
