package com.studyspot.reservation.room;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.studyspot.common.error.NotFoundException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.timelimiter.TimeLimiterRegistry;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JCircuitBreakerFactory;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JConfigurationProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;

class RoomGatewayTest {

    private static final RoomDetails ROOM =
            new RoomDetails(2L, "Room 1.02", 6, true, LocalTime.of(8, 0), LocalTime.of(22, 0));

    private final RoomClient client = mock(RoomClient.class);
    private Resilience4JCircuitBreakerFactory factory;
    private RoomGateway gateway;

    @BeforeEach
    void setUp() {
        RoomServiceProperties properties = new RoomServiceProperties("http://localhost:1",
                Duration.ofSeconds(1), Duration.ofSeconds(1),
                new RoomServiceProperties.CircuitBreaker(10, 5, 50, Duration.ofMinutes(1), 2));
        Resilience4JConfigurationProperties cloudProperties = new Resilience4JConfigurationProperties();
        cloudProperties.setDisableTimeLimiter(true);
        factory = new Resilience4JCircuitBreakerFactory(CircuitBreakerRegistry.ofDefaults(),
                TimeLimiterRegistry.ofDefaults(), null, cloudProperties);
        new RoomClientConfig().roomServiceCircuitBreaker(properties).customize(factory);
        gateway = new RoomGateway(client, factory);
    }

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void returnsRoomAndForwardsCallerToken() {
        Jwt jwt = Jwt.withTokenValue("token-123").header("alg", "HS256").subject("user")
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
        when(client.getRoom(eq(2L), eq("Bearer token-123"), isNull())).thenReturn(ROOM);

        assertThat(gateway.getRoom(2L)).isEqualTo(ROOM);
    }

    @Test
    void notFoundIsBusinessAnswerAndDoesNotOpenCircuit() {
        when(client.getRoom(anyLong(), any(), any())).thenThrow(notFound());

        for (int i = 0; i < 10; i++) {
            assertThatThrownBy(() -> gateway.getRoom(99L)).isInstanceOf(NotFoundException.class);
        }

        assertThat(circuitState()).isEqualTo(CircuitBreaker.State.CLOSED);
        verify(client, times(10)).getRoom(anyLong(), any(), any());
    }

    @Test
    void connectionFailureBecomes503() {
        when(client.getRoom(anyLong(), any(), any())).thenThrow(new ResourceAccessException("Connection refused"));

        assertThatThrownBy(() -> gateway.getRoom(2L))
                .isInstanceOf(RoomServiceUnavailableException.class)
                .satisfies(ex -> assertThat(((RoomServiceUnavailableException) ex).getStatus())
                        .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }

    @Test
    void serverErrorBecomes503() {
        when(client.getRoom(anyLong(), any(), any())).thenThrow(
                HttpServerErrorException.create(HttpStatus.INTERNAL_SERVER_ERROR, "boom",
                        HttpHeaders.EMPTY, new byte[0], StandardCharsets.UTF_8));

        assertThatThrownBy(() -> gateway.getRoom(2L)).isInstanceOf(RoomServiceUnavailableException.class);
    }

    @Test
    void circuitOpensAfterRepeatedFailuresAndStopsCallingRoomService() {
        when(client.getRoom(anyLong(), any(), any())).thenThrow(new ResourceAccessException("Read timed out"));

        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> gateway.getRoom(2L)).isInstanceOf(RoomServiceUnavailableException.class);
        }
        assertThat(circuitState()).isEqualTo(CircuitBreaker.State.OPEN);

        assertThatThrownBy(() -> gateway.getRoom(2L)).isInstanceOf(RoomServiceUnavailableException.class);
        verify(client, times(5)).getRoom(anyLong(), any(), any());
    }

    private CircuitBreaker.State circuitState() {
        return factory.getCircuitBreakerRegistry().circuitBreaker(RoomClientConfig.CIRCUIT_BREAKER_ID).getState();
    }

    private static HttpClientErrorException notFound() {
        return HttpClientErrorException.create(HttpStatus.NOT_FOUND, "Not Found",
                HttpHeaders.EMPTY, new byte[0], StandardCharsets.UTF_8);
    }
}
