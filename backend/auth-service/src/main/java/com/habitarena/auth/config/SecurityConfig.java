package com.habitarena.auth.config;

import com.habitarena.auth.security.JwtAuthenticationFilter;
import com.habitarena.auth.security.JwtVerifier;
import com.habitarena.auth.security.RestAuthenticationEntryPoint;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Cấu hình bảo mật của auth-service (lớp kiểm tra thứ hai sau Gateway, T003 mục 9.1):
 * - Stateless: không session, không CSRF/form login/HTTP Basic; xác thực bằng JWT Bearer.
 * - Health/info và API nội bộ (/internal/**, bảo vệ bằng X-Internal-Token) không cần JWT.
 * - /api/v1/admin/** chỉ dành cho SYSTEM_ADMIN (MEMBER nhận 403 FORBIDDEN).
 * - Mọi API còn lại cần JWT hợp lệ; phân quyền chi tiết dùng @PreAuthorize("hasRole('...')").
 */
@Configuration
@EnableMethodSecurity
@EnableConfigurationProperties(JwtProperties.class)
public class SecurityConfig {

    static final String[] PUBLIC_ENDPOINTS = {
            "/actuator/health",
            "/actuator/health/**",
            "/actuator/info",
            // API nội bộ không dùng JWT mà dùng X-Internal-Token, xem InternalTokenFilter
            "/internal/**",
            // Đăng ký, đăng nhập, làm mới token không cần access token (openapi: security: [])
            "/api/v1/auth/register",
            "/api/v1/auth/login",
            "/api/v1/auth/refresh"
    };

    static final String ADMIN_ENDPOINTS = "/api/v1/admin/**";
    static final String SYSTEM_ADMIN = "SYSTEM_ADMIN";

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
                        .requestMatchers(ADMIN_ENDPOINTS).hasRole(SYSTEM_ADMIN)
                        .anyRequest().authenticated())
                .addFilterBefore(new JwtAuthenticationFilter(jwtVerifier), UsernamePasswordAuthenticationFilter.class)
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(restEntryPoint)
                        .accessDeniedHandler(restEntryPoint))
                .build();
    }

    /** Mã hoá mật khẩu bằng BCrypt (cost 10), không bao giờ lưu mật khẩu gốc. */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }
}
