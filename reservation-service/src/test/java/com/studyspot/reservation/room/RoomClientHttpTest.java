package com.studyspot.reservation.room;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.studyspot.common.error.NotFoundException;
import com.sun.net.httpserver.HttpServer;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.timelimiter.TimeLimiterRegistry;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalTime;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JCircuitBreakerFactory;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JConfigurationProperties;

class RoomClientHttpTest {

    private HttpServer server;

    @AfterEach
    void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void readsRoomContract() throws IOException {
        AtomicReference<String> path = new AtomicReference<>();
        start(200, 0, """
                {"id":2,"name":"Room 1.02 Group","floor":1,"capacity":6,"active":true,
                 "openFrom":"08:00:00","openTo":"22:00:00",
                 "equipment":[{"id":1,"type":"WHITEBOARD","quantity":1}]}
                """, path);

        RoomDetails room = gateway(Duration.ofSeconds(1)).getRoom(2L);

        assertThat(path.get()).isEqualTo("/api/v1/rooms/2");
        assertThat(room).isEqualTo(new RoomDetails(2L, "Room 1.02 Group", 6, true,
                LocalTime.of(8, 0), LocalTime.of(22, 0)));
    }

    @Test
    void unknownRoomIs404() throws IOException {
        start(404, 0, "{\"title\":\"Resource not found\"}", new AtomicReference<>());

        assertThatThrownBy(() -> gateway(Duration.ofSeconds(1)).getRoom(99L))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void slowRoomServiceHitsReadTimeoutAndBecomes503() throws IOException {
        start(200, 1500, "{}", new AtomicReference<>());

        long started = System.nanoTime();
        assertThatThrownBy(() -> gateway(Duration.ofMillis(200)).getRoom(2L))
                .isInstanceOf(RoomServiceUnavailableException.class);
        assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(Duration.ofMillis(1200));
    }

    @Test
    void stoppedRoomServiceBecomes503() throws IOException {
        int port;
        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }

        assertThatThrownBy(() -> gateway("http://localhost:" + port, Duration.ofSeconds(1)).getRoom(2L))
                .isInstanceOf(RoomServiceUnavailableException.class);
    }

    private void start(int status, long delayMillis, String body, AtomicReference<String> path) throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/", exchange -> {
            path.set(exchange.getRequestURI().getPath());
            try {
                Thread.sleep(delayMillis);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            try {
                exchange.sendResponseHeaders(status, bytes.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(bytes);
                }
            } catch (IOException ignored) {
                exchange.close();
            }
        });
        server.start();
    }

    private RoomGateway gateway(Duration readTimeout) {
        return gateway("http://localhost:" + server.getAddress().getPort(), readTimeout);
    }

    private static RoomGateway gateway(String url, Duration readTimeout) {
        RoomServiceProperties properties = new RoomServiceProperties(url, Duration.ofMillis(500), readTimeout,
                new RoomServiceProperties.CircuitBreaker(10, 5, 50, Duration.ofSeconds(10), 2));
        Resilience4JConfigurationProperties cloudProperties = new Resilience4JConfigurationProperties();
        cloudProperties.setDisableTimeLimiter(true);
        Resilience4JCircuitBreakerFactory factory = new Resilience4JCircuitBreakerFactory(
                CircuitBreakerRegistry.ofDefaults(), TimeLimiterRegistry.ofDefaults(), null, cloudProperties);
        new RoomClientConfig().roomServiceCircuitBreaker(properties).customize(factory);
        return new RoomGateway(RoomClientConfig.createClient(properties), factory);
    }
}
