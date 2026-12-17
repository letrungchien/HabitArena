package com.habitarena.gateway.config;

import com.habitarena.gateway.security.JwtAuthenticationManager;
import com.habitarena.gateway.security.SecurityErrorWriter;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.CredentialsExpiredException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.web.server.SecurityWebFiltersOrder;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.authentication.AuthenticationWebFilter;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;
import reactor.core.publisher.Mono;

/**
 * Bảo mật ở Gateway:
 * - Stateless, tắt CSRF/basic/form; bật CORS theo {@link CorsConfig}.
 * - Công khai: health/info, đăng ký/đăng nhập/refresh, /ws (WebSocket xác thực khi CONNECT).
 * - /api/v1/admin/** chỉ SYSTEM_ADMIN (MEMBER nhận 403 FORBIDDEN ngay tại biên, T019).
 * - /api/v1/** còn lại cần JWT hợp lệ (kiểm tra chữ ký, hạn, issuer).
 * - Chặn tuyệt đối API nội bộ /internal/** từ bên ngoài.
 */
@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class SecurityConfig {

    private static final String BEARER_PREFIX = "Bearer ";

    @Bean
    SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http,
                                                  JwtAuthenticationManager authenticationManager,
                                                  SecurityErrorWriter errorWriter) {
        AuthenticationWebFilter jwtFilter = new AuthenticationWebFilter(authenticationManager);
        jwtFilter.setServerAuthenticationConverter(exchange -> {
            String header = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
            if (header == null || !header.startsWith(BEARER_PREFIX)) {
                return Mono.empty();
            }
            String token = header.substring(BEARER_PREFIX.length()).trim();
            return Mono.just(UsernamePasswordAuthenticationToken.unauthenticated(token, token));
        });
        jwtFilter.setAuthenticationFailureHandler((webFilterExchange, ex) -> ex instanceof CredentialsExpiredException
                ? errorWriter.write(webFilterExchange.getExchange(), HttpStatus.UNAUTHORIZED,
                        "TOKEN_EXPIRED", "Phiên đăng nhập đã hết hạn.")
                : errorWriter.write(webFilterExchange.getExchange(), HttpStatus.UNAUTHORIZED,
                        "UNAUTHORIZED", "Bạn cần đăng nhập để tiếp tục."));

        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
                .cors(Customizer.withDefaults())
                .addFilterAt(jwtFilter, SecurityWebFiltersOrder.AUTHENTICATION)
                .authorizeExchange(ex -> ex
                        .pathMatchers(HttpMethod.OPTIONS).permitAll()
                        .pathMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                        // API nội bộ chỉ gọi trực tiếp giữa các service trong mạng Docker
                        .pathMatchers("/internal/**", "/api/v1/internal/**").denyAll()
                        .pathMatchers(HttpMethod.POST,
                                "/api/v1/auth/register", "/api/v1/auth/login", "/api/v1/auth/refresh").permitAll()
                        .pathMatchers("/ws/**").permitAll()
                        .pathMatchers("/api/v1/admin/**").hasRole("SYSTEM_ADMIN")
                        .anyExchange().authenticated())
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((exchange, ex) -> errorWriter.write(exchange,
                                HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Bạn cần đăng nhập để tiếp tục."))
                        .accessDeniedHandler((exchange, ex) -> errorWriter.write(exchange,
                                HttpStatus.FORBIDDEN, "FORBIDDEN", "Bạn không có quyền thực hiện thao tác này.")))
                .build();
    }
}
