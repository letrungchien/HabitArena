package com.habitarena.gateway.security;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.CredentialsExpiredException;
import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * Kiểm tra chữ ký và hạn JWT ở biên (T003 mục 9.1). Token hợp lệ → request đi tiếp xuống service
 * (header Authorization giữ nguyên để service kiểm tra lại). Token sai/hết hạn → chặn ngay tại Gateway.
 */
@Component
public class JwtAuthenticationManager implements ReactiveAuthenticationManager {

    private final JwtVerifier jwtVerifier;

    public JwtAuthenticationManager(JwtVerifier jwtVerifier) {
        this.jwtVerifier = jwtVerifier;
    }

    @Override
    public Mono<Authentication> authenticate(Authentication authentication) {
        String token = String.valueOf(authentication.getCredentials());
        return Mono.fromCallable(() -> jwtVerifier.verify(token))
                .<Authentication>map(user -> UsernamePasswordAuthenticationToken.authenticated(
                        user, token, List.of(new SimpleGrantedAuthority("ROLE_" + user.role()))))
                .onErrorMap(ExpiredJwtException.class, e -> new CredentialsExpiredException("Token expired", e))
                .onErrorMap(e -> !(e instanceof CredentialsExpiredException),
                        e -> new BadCredentialsException("Invalid token", e));
    }
}
