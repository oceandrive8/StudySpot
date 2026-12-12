package com.studyspot.reservation.room;

import com.studyspot.common.error.NotFoundException;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.circuitbreaker.resilience4j.Resilience4JCircuitBreakerFactory;
import org.springframework.cloud.client.circuitbreaker.Customizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

@Configuration
@EnableConfigurationProperties(RoomServiceProperties.class)
public class RoomClientConfig {

    public static final String CIRCUIT_BREAKER_ID = "roomService";

    @Bean
    RoomClient roomClient(RoomServiceProperties properties) {
        return createClient(properties);
    }

    @Bean
    Customizer<Resilience4JCircuitBreakerFactory> roomServiceCircuitBreaker(RoomServiceProperties properties) {
        CircuitBreakerConfig config = circuitBreakerConfig(properties.circuitBreaker());
        return factory -> factory.configure(builder -> builder.circuitBreakerConfig(config), CIRCUIT_BREAKER_ID);
    }

    static RoomClient createClient(RoomServiceProperties properties) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.connectTimeout());
        requestFactory.setReadTimeout(properties.readTimeout());

        RestClient restClient = RestClient.builder()
                .baseUrl(properties.url())
                .requestFactory(requestFactory)
                .build();

        return HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient))
                .build()
                .createClient(RoomClient.class);
    }

    static CircuitBreakerConfig circuitBreakerConfig(RoomServiceProperties.CircuitBreaker settings) {
        return CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(settings.slidingWindowSize())
                .minimumNumberOfCalls(settings.minimumNumberOfCalls())
                .failureRateThreshold(settings.failureRateThreshold())
                .waitDurationInOpenState(settings.waitDurationInOpenState())
                .permittedNumberOfCallsInHalfOpenState(settings.permittedCallsInHalfOpenState())
                .ignoreExceptions(NotFoundException.class, HttpClientErrorException.class)
                .build();
    }
}
