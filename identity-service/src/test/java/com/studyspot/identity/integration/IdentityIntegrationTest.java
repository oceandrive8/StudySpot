package com.studyspot.identity.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.studyspot.identity.domain.Role;
import com.studyspot.identity.web.dto.TokenResponse;
import com.studyspot.identity.web.dto.UserResponse;

// Когда D сделает базовый класс Testcontainers — наследоваться от него.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Testcontainers
class IdentityIntegrationTest {
    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private TestRestTemplate rest;

    private String login(String email, String password) {
        ResponseEntity<TokenResponse> response = rest.postForEntity("/api/v1/auth/login",
                Map.of("email", email, "password", password), TokenResponse.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return response.getBody().accessToken();
    }

    private <T> ResponseEntity<T> getWithToken(String path, String token, Class<T> type) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) {
            headers.setBearerAuth(token);
        }
        return rest.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), type);
    }

    @Test
    void registerLoginAndFetchOwnProfile() {
        ResponseEntity<UserResponse> registered = rest.postForEntity("/api/v1/auth/register",
                Map.of("email", "Fresh.Student@StudySpot.local", "fullName", "Fresh Student", "password", "Fresh1234"),
                UserResponse.class);
        assertThat(registered.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(registered.getHeaders().getLocation()).isNotNull();
        assertThat(registered.getBody().id()).isGreaterThanOrEqualTo(100L);

        String token = login("fresh.student@studyspot.local", "Fresh1234");

        ResponseEntity<UserResponse> me = getWithToken("/api/v1/users/me", token, UserResponse.class);
        assertThat(me.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(me.getBody().email()).isEqualTo("fresh.student@studyspot.local");
        assertThat(me.getBody().roles()).containsExactly(Role.STUDENT);
    }

    @Test
    void registeringTheSameEmailTwiceGives409() {
        Map<String, String> body = Map.of("email", "twice@studyspot.local", "fullName", "Twice", "password", "Twice1234");
        assertThat(rest.postForEntity("/api/v1/auth/register", body, String.class).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
        assertThat(rest.postForEntity("/api/v1/auth/register", body, String.class).getStatusCode())
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void seededAdminCanSearchButSeededStudentCannot() {
        String admin = login("admin1@studyspot.local", "Admin123");
        String student = login("student1@studyspot.local", "Student123");

        ResponseEntity<String> asAdmin = getWithToken("/api/v1/users?role=STUDENT&size=10", admin, String.class);
        assertThat(asAdmin.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(asAdmin.getBody()).contains("student1@studyspot.local", "banned.student@studyspot.local");

        assertThat(getWithToken("/api/v1/users", student, String.class).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void protectedEndpointWithoutTokenGives401() {
        assertThat(getWithToken("/api/v1/users/me", null, String.class).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void wrongPasswordGives401() {
        ResponseEntity<String> response = rest.postForEntity("/api/v1/auth/login",
                Map.of("email", "student1@studyspot.local", "password", "Wrong1234"), String.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}
