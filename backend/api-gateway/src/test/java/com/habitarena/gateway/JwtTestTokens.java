package com.habitarena.gateway;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

/** Tạo JWT cho test với cùng secret trong application-test.yml. */
final class JwtTestTokens {

    static final String SECRET = "test-secret-key-for-unit-tests-only-0123456789";

    private JwtTestTokens() {
    }

    /** Token hợp lệ của một MEMBER. */
    static String valid() {
        return issuedAt(Instant.now(), "MEMBER");
    }

    /** Token hợp lệ của quản trị viên hệ thống. */
    static String admin() {
        return issuedAt(Instant.now(), "SYSTEM_ADMIN");
    }

    static String expired() {
        return issuedAt(Instant.now().minus(Duration.ofHours(1)), "MEMBER");
    }

    private static String issuedAt(Instant issuedAt, String role) {
        return Jwts.builder()
                .issuer("habitarena")
                .subject("101")
                .claim("email", "chien@habitarena.vn")
                .claim("role", role)
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(issuedAt.plus(Duration.ofMinutes(15))))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }
}
