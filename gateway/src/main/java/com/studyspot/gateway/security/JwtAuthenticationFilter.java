package com.studyspot.gateway.security;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

import reactor.core.publisher.Mono;

import com.studyspot.common.security.JwtClaimNames;
import com.studyspot.common.security.JwtService;

// Отсекает запросы без валидного токена до маршрутизации. Токен пересылается дальше, сервисы проверяют его ещё раз.
@Component
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {
    // Фильтр correlation-id (C) должен иметь HIGHEST_PRECEDENCE, чтобы id был и в ответах 401.
    public static final int ORDER = Ordered.HIGHEST_PRECEDENCE + 10;
    public static final String USER_ID_HEADER = "X-User-Id";
    public static final String USER_ROLES_HEADER = "X-User-Roles";
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;

    public JwtAuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();

        if (HttpMethod.OPTIONS.equals(request.getMethod()) || PublicEndpoints.isPublic(request)) {
            return chain.filter(withoutIdentityHeaders(exchange));
        }

        String header = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
            return unauthorized(exchange, "Missing bearer token");
        }

        Jwt jwt;
        try {
            jwt = jwtService.decode(header.substring(BEARER_PREFIX.length()).trim());
        } catch (JwtException e) {
            return unauthorized(exchange, "Invalid or expired token");
        }

        List<String> roles = jwt.getClaimAsStringList(JwtClaimNames.ROLES);
        // X-User-Id и X-User-Roles только для логов, сервисы им не доверяют. Копии от клиента удаляем.
        ServerHttpRequest mutated = request.mutate()
                .headers(h -> {
                    h.remove(USER_ID_HEADER);
                    h.remove(USER_ROLES_HEADER);
                    h.set(USER_ID_HEADER, jwt.getSubject());
                    h.set(USER_ROLES_HEADER, roles == null ? "" : String.join(",", roles));
                })
                .build();
        return chain.filter(exchange.mutate().request(mutated).build());
    }

    @Override
    public int getOrder() {
        return ORDER;
    }

    private static ServerWebExchange withoutIdentityHeaders(ServerWebExchange exchange) {
        ServerHttpRequest cleaned = exchange.getRequest().mutate()
                .headers(h -> {
                    h.remove(USER_ID_HEADER);
                    h.remove(USER_ROLES_HEADER);
                })
                .build();
        return exchange.mutate().request(cleaned).build();
    }

    private static Mono<Void> unauthorized(ServerWebExchange exchange, String detail) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        response.getHeaders().set(HttpHeaders.WWW_AUTHENTICATE, "Bearer");

        String body = """
                {"type":"about:blank","title":"Unauthorized","status":401,"detail":"%s","instance":"%s"}"""
                .formatted(detail, escape(exchange.getRequest().getPath().value()));
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
