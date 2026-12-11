
package com.studyspot.gateway.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;

import reactor.core.publisher.Mono;

import com.studyspot.common.security.JwtProperties;
import com.studyspot.common.security.JwtService;

class JwtAuthenticationFilterTest {

    private static final UUID STUDENT_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000001");

    private final JwtService jwtService = new JwtService(
            new JwtProperties(
                    "gateway-test-secret-0123456789-abcdefg",
                    Duration.ofHours(1),
                    "studyspot"));

    private final JwtAuthenticationFilter filter =
            new JwtAuthenticationFilter(jwtService);

    private final AtomicReference<ServerWebExchange> forwarded =
            new AtomicReference<>();

    private final GatewayFilterChain chain = exchange -> {
        forwarded.set(exchange);
        return Mono.empty();
    };

    @Test
    void requestWithoutTokenIsRejectedWith401() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/rooms"));

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(exchange.getResponse().getBodyAsString().block())
                .contains("Missing bearer token");
        assertThat(forwarded.get()).isNull();
    }

    @Test
    void invalidTokenIsRejectedWith401() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/rooms")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer not.a.token"));

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(forwarded.get()).isNull();
    }

    @Test
    void loginAndRegisterArePublic() {
        filter.filter(
                MockServerWebExchange.from(
                        MockServerHttpRequest.post("/api/v1/auth/login")),
                chain).block();

        assertThat(forwarded.get()).isNotNull();

        forwarded.set(null);

        filter.filter(
                MockServerWebExchange.from(
                        MockServerHttpRequest.post("/api/v1/auth/register")),
                chain).block();

        assertThat(forwarded.get()).isNotNull();
    }

    @Test
    void getOnLoginPathIsNotPublic() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/auth/login"));

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void validTokenIsForwardedWithAuthorizationAndUserHeaders() {
        String token = jwtService.issue(
                STUDENT_ID,
                "student1@studyspot.local",
                List.of("STUDENT")).value();

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/reservations/my")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .header(JwtAuthenticationFilter.USER_ID_HEADER, "999"));

        filter.filter(exchange, chain).block();

        HttpHeaders headers = forwarded.get().getRequest().getHeaders();

        assertThat(headers.getFirst(HttpHeaders.AUTHORIZATION))
                .isEqualTo("Bearer " + token);

        assertThat(headers.get(JwtAuthenticationFilter.USER_ID_HEADER))
                .containsExactly(STUDENT_ID.toString());

        assertThat(headers.getFirst(JwtAuthenticationFilter.USER_ROLES_HEADER))
                .isEqualTo("STUDENT");
    }

    @Test
    void spoofedUserHeaderIsStrippedOnPublicPaths() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/v1/auth/login")
                        .header(JwtAuthenticationFilter.USER_ID_HEADER, "3"));

        filter.filter(exchange, chain).block();

        assertThat(forwarded.get().getRequest().getHeaders()
                .getFirst(JwtAuthenticationFilter.USER_ID_HEADER))
                .isNull();
    }
}
