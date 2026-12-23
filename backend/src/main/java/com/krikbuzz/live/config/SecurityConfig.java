package com.krikbuzz.live.config;

import jakarta.servlet.DispatcherType;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

        http.authorizeHttpRequests(auth -> auth
                .dispatcherTypeMatchers(DispatcherType.ERROR)
                .permitAll()
                .requestMatchers(
                        "/api/health",
                        "/actuator/health"
                ).permitAll()
                .requestMatchers(
                        HttpMethod.GET,
                        "/api/matches",
                        "/api/matches/*/balls"
                ).permitAll()
                .anyRequest().denyAll()
        );

        return http.build();
    }
}