package com.studyspot.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import com.studyspot.common.web.Headers;
import com.studyspot.gateway.filter.CorrelationIdFilter;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

class CorrelationIdFilterTest {

    private final CorrelationIdFilter filter = new CorrelationIdFilter();

    @Test
    void generatesIdWhenMissingAndForwardsIt() {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/rooms"));
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();

        filter.filter(exchange, capture(forwarded)).block();

        String downstream = forwarded.get().getRequest().getHeaders().getFirst(Headers.CORRELATION_ID);
        assertThat(downstream).isNotBlank().hasSize(36);
        assertThat(exchange.getResponse().getHeaders().getFirst(Headers.CORRELATION_ID)).isEqualTo(downstream);
    }

    @Test
    void keepsValidIncomingId() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/rooms").header(Headers.CORRELATION_ID, "demo-12345678"));
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();

        filter.filter(exchange, capture(forwarded)).block();

        assertThat(forwarded.get().getRequest().getHeaders().getFirst(Headers.CORRELATION_ID))
                .isEqualTo("demo-12345678");
    }

    @Test
    void replacesUnsafeIncomingId() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/rooms").header(Headers.CORRELATION_ID, "bad id\nwith newline"));
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();

        filter.filter(exchange, capture(forwarded)).block();

        assertThat(forwarded.get().getRequest().getHeaders().getFirst(Headers.CORRELATION_ID))
                .isNotEqualTo("bad id\nwith newline").hasSize(36);
    }

    private static GatewayFilterChain capture(AtomicReference<ServerWebExchange> ref) {
        return ex -> {
            ref.set(ex);
            return Mono.empty();
        };
    }
}
