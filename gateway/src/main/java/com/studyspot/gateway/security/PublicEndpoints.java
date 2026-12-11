
package com.studyspot.gateway.security;

import java.util.List;

import org.springframework.http.HttpMethod;
import org.springframework.http.server.PathContainer;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

public final class PublicEndpoints {
    private record Rule(HttpMethod method, PathPattern pattern) {
        boolean matches(HttpMethod requestMethod, PathContainer path) {
            return (method == null || method.equals(requestMethod)) && pattern.matches(path);
        }
    }

    private static final PathPatternParser PARSER = PathPatternParser.defaultInstance;

    private static final List<Rule> RULES = List.of(
            rule(HttpMethod.POST, "/api/v1/auth/register"),
            rule(HttpMethod.POST, "/api/v1/auth/login"),
            rule(null, "/actuator/health/**"),
            rule(null, "/actuator/info"),

            rule(null, "/swagger-ui.html"),
            rule(null, "/swagger-ui/**"),
            rule(null, "/v3/api-docs/**"),
            rule(null, "/webjars/**"),

            rule(null, "/docs/**"),
            rule(null, "/*/v3/api-docs"),
            rule(null, "/*/v3/api-docs/**"));

    private PublicEndpoints() {
    }

    public static boolean isPublic(ServerHttpRequest request) {
        PathContainer path = request.getPath().pathWithinApplication();
        return RULES.stream().anyMatch(rule -> rule.matches(request.getMethod(), path));
    }

    private static Rule rule(HttpMethod method, String pattern) {
        return new Rule(method, PARSER.parse(pattern));
    }
}
