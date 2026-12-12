package com.studyspot.reservation.room;

import com.studyspot.common.error.NotFoundException;
import com.studyspot.common.web.Headers;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import org.springframework.cloud.client.circuitbreaker.CircuitBreaker;
import org.springframework.cloud.client.circuitbreaker.CircuitBreakerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Component
public class RoomGateway {

    private final RoomClient client;
    private final CircuitBreaker circuitBreaker;

    public RoomGateway(RoomClient client, CircuitBreakerFactory<?, ?> circuitBreakerFactory) {
        this.client = client;
        this.circuitBreaker = circuitBreakerFactory.create(RoomClientConfig.CIRCUIT_BREAKER_ID);
    }

    public RoomDetails getRoom(Long roomId) {
        String authorization = currentAuthorization();
        String correlationId = currentCorrelationId();
        return circuitBreaker.run(() -> fetch(roomId, authorization, correlationId), RoomGateway::fallback);
    }

    private RoomDetails fetch(Long roomId, String authorization, String correlationId) {
        try {
            return client.getRoom(roomId, authorization, correlationId);
        } catch (HttpClientErrorException.NotFound ex) {
            throw NotFoundException.of("Room", roomId);
        }
    }

    private static RoomDetails fallback(Throwable failure) {
        Throwable cause = unwrap(failure);
        if (cause instanceof NotFoundException notFound) {
            throw notFound;
        }
        throw new RoomServiceUnavailableException(cause);
    }

    private static Throwable unwrap(Throwable failure) {
        Throwable current = failure;
        while ((current instanceof ExecutionException || current instanceof CompletionException)
                && current.getCause() != null) {
            current = current.getCause();
        }
        return current;
    }

    private static String currentAuthorization() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwt) {
            return "Bearer " + jwt.getToken().getTokenValue();
        }
        return null;
    }

    private static String currentCorrelationId() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            return attributes.getRequest().getHeader(Headers.CORRELATION_ID);
        }
        return null;
    }
}
