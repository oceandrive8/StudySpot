package com.studyspot.common.security;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "studyspot.security")
public record StudySpotSecurityProperties(
        @DefaultValue({
                "/actuator/health/**",
                "/actuator/info",
                "/actuator/prometheus",
                "/v3/api-docs/**",
                "/swagger-ui/**",
                "/swagger-ui.html"
        }) List<String> publicPaths) {
    public String[] publicPathArray() {
        return publicPaths.toArray(String[]::new);
    }
}
