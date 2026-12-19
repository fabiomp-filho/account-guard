package com.fabiomartins.accountguard.gateway.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Rejects requests without a valid JWT before they reach any service.
 * The services validate the token again (defense in depth), so a request that
 * bypasses the gateway inside the network is still checked.
 */
@Configuration
public class SecurityConfig {

    private static final String AUTH_ENDPOINTS = "/api/v1/auth/**";
    private static final String HEALTH_ENDPOINTS = "/actuator/health/**";
    private static final String METRICS_ENDPOINT = "/actuator/prometheus";

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, AUTH_ENDPOINTS).permitAll()
                        .requestMatchers(HEALTH_ENDPOINTS, METRICS_ENDPOINT).permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()))
                .build();
    }
}
