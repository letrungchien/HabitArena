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

    static String valid() {
        return issuedAt(Instant.now());
    }

    static String expired() {
        return issuedAt(Instant.now().minus(Duration.ofHours(1)));
    }

    private static String issuedAt(Instant issuedAt) {
        return Jwts.builder()
                .issuer("habitarena")
                .subject("101")
                .claim("email", "chien@habitarena.vn")
                .claim("role", "MEMBER")
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(issuedAt.plus(Duration.ofMinutes(15))))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }
}
