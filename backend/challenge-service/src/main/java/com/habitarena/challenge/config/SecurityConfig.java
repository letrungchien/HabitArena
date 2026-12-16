package com.habitarena.challenge.config;

import com.habitarena.challenge.security.JwtAuthenticationFilter;
import com.habitarena.challenge.security.JwtVerifier;
import com.habitarena.challenge.security.RestAuthenticationEntryPoint;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Cấu hình bảo mật của challenge-service (lớp kiểm tra thứ hai sau Gateway, T003 mục 9.1):
 * - Stateless: không session, không CSRF/form login/HTTP Basic; xác thực bằng JWT Bearer.
 * - Health/info không cần JWT. WebSocket /ws xác thực JWT khi CONNECT (làm ở task realtime).
 * - Mọi API còn lại cần JWT hợp lệ; phân quyền chi tiết dùng @PreAuthorize("hasRole('...')").
 */
@Configuration
@EnableMethodSecurity
@EnableConfigurationProperties(JwtProperties.class)
public class SecurityConfig {

    static final String[] PUBLIC_ENDPOINTS = {
            "/actuator/health",
            "/actuator/health/**",
            "/actuator/info"
    };

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, JwtVerifier jwtVerifier,
                                            RestAuthenticationEntryPoint restEntryPoint) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(PUBLIC_ENDPOINTS).permitAll()
                        .anyRequest().authenticated())
                .addFilterBefore(new JwtAuthenticationFilter(jwtVerifier), UsernamePasswordAuthenticationFilter.class)
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(restEntryPoint)
                        .accessDeniedHandler(restEntryPoint))
                .build();
    }
}
