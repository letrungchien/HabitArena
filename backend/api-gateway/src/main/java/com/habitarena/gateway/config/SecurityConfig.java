package com.habitarena.gateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

/**
 * Bảo mật ở Gateway: tắt session/CSRF (API stateless), bật CORS theo {@link CorsConfig},
 * mở health/info cho Docker kiểm tra, chặn tuyệt đối API nội bộ /internal/** từ bên ngoài.
 */
@Configuration
public class SecurityConfig {

    @Bean
    SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .cors(Customizer.withDefaults())
                .authorizeExchange(ex -> ex
                        .pathMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                        // API nội bộ chỉ gọi trực tiếp giữa các service trong mạng Docker
                        .pathMatchers("/internal/**", "/api/v1/internal/**").denyAll()
                        .anyExchange().permitAll())
                .build();
    }
}
