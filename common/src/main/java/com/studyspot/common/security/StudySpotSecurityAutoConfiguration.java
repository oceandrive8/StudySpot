package com.studyspot.common.security;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.security.access.expression.method.DefaultMethodSecurityExpressionHandler;
import org.springframework.security.access.expression.method.MethodSecurityExpressionHandler;
import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.access.hierarchicalroles.RoleHierarchyImpl;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;

// Подключается сама в каждом servlet-сервисе с зависимостью common. Свой SecurityFilterChain в сервисе заменяет дефолтный.
// Имена классов заданы строками (beforeName), чтобы не зависеть от пакетов Spring Boot 3 или 4.
@AutoConfiguration(beforeName = {
        // Boot 3 package names
        "org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration",
        "org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration",
        "org.springframework.boot.autoconfigure.security.oauth2.resource.servlet.OAuth2ResourceServerAutoConfiguration",
        // Boot 4 package names
        "org.springframework.boot.security.autoconfigure.SecurityAutoConfiguration",
        "org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration",
        "org.springframework.boot.security.oauth2.server.resource.autoconfigure.servlet.OAuth2ResourceServerAutoConfiguration"
})
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass(HttpSecurity.class)
@EnableConfigurationProperties({JwtProperties.class, StudySpotSecurityProperties.class})
@EnableMethodSecurity
public class StudySpotSecurityAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public JwtService jwtService(JwtProperties properties) {
        return new JwtService(properties);
    }

    @Bean
    @ConditionalOnMissingBean
    public JwtDecoder jwtDecoder(JwtService jwtService) {
        return jwtService.decoder();
    }

    @Bean
    @ConditionalOnMissingBean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName(JwtClaimNames.ROLES);
        authorities.setAuthorityPrefix(Roles.ROLE_PREFIX);

        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);

        return converter;
    }

    // ADMIN > LIBRARIAN > STUDENT: hasRole('STUDENT') пропускает и библиотекаря, и админа.
    @Bean
    @ConditionalOnMissingBean
    public static RoleHierarchy roleHierarchy() {
        return RoleHierarchyImpl.fromHierarchy("""
                ROLE_ADMIN > ROLE_LIBRARIAN
                ROLE_LIBRARIAN > ROLE_STUDENT
                """);
    }

    // Чтобы иерархия ролей работала и в @PreAuthorize.
    @Bean
    @ConditionalOnMissingBean
    public static MethodSecurityExpressionHandler methodSecurityExpressionHandler(RoleHierarchy roleHierarchy) {
        DefaultMethodSecurityExpressionHandler handler = new DefaultMethodSecurityExpressionHandler();
        handler.setRoleHierarchy(roleHierarchy);
        return handler;
    }

    @Bean("authz")
    @ConditionalOnMissingBean(name = "authz")
    public AuthorizationRules authz(RoleHierarchy roleHierarchy) {
        return new AuthorizationRules(roleHierarchy);
    }

    @Bean("studySpotAuthenticationEntryPoint")
    public AuthenticationEntryPoint studySpotAuthenticationEntryPoint() {
        return ProblemDetailSecurityHandlers.authenticationEntryPoint();
    }

    @Bean("studySpotAccessDeniedHandler")
    public AccessDeniedHandler studySpotAccessDeniedHandler() {
        return ProblemDetailSecurityHandlers.accessDeniedHandler();
    }

    @Bean
    @ConditionalOnMissingBean(SecurityFilterChain.class)
    public SecurityFilterChain studySpotDefaultSecurityFilterChain(
            HttpSecurity http,
            JwtAuthenticationConverter converter,
            @Qualifier("studySpotAuthenticationEntryPoint") AuthenticationEntryPoint entryPoint,
            @Qualifier("studySpotAccessDeniedHandler") AccessDeniedHandler accessDeniedHandler,
            StudySpotSecurityProperties properties) throws Exception {
        StudySpotHttpSecurity.apply(http, converter, entryPoint, accessDeniedHandler);
        http.authorizeHttpRequests(auth -> auth
                .requestMatchers(properties.publicPathArray()).permitAll()
                .anyRequest().authenticated());
        return http.build();
    }
}
