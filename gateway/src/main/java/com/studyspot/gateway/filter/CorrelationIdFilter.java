package com.studyspot.gateway.filter;

import com.studyspot.common.web.Headers;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Gives every request a correlation id before routing.
 * <ul>
 *   <li>A valid incoming {@code X-Correlation-Id} is kept (so a client can trace its own calls).</li>
 *   <li>Otherwise a new UUID is generated.</li>
 *   <li>The id is forwarded downstream and returned in the response header.</li>
 * </ul>
 * Services put it into their logs (logging format: D).
 */
@Component
public class CorrelationIdFilter implements GlobalFilter, Ordered {

    private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9-]{8,64}");

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String incoming = exchange.getRequest().getHeaders().getFirst(Headers.CORRELATION_ID);
        String correlationId = incoming != null && SAFE_ID.matcher(incoming).matches()
                ? incoming
                : UUID.randomUUID().toString();

        ServerHttpRequest request = exchange.getRequest().mutate()
                .headers(h -> h.set(Headers.CORRELATION_ID, correlationId))
                .build();
        exchange.getResponse().getHeaders().set(Headers.CORRELATION_ID, correlationId);

        return chain.filter(exchange.mutate().request(request).build());
    }

    /** Runs first, so even the auth filter (A) can log with the id. */
    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
