package com.habitarena.habit.support;

import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

/**
 * Tạo JWT cho test với cùng secret trong application-test.yml, kể cả các token "xấu"
 * (sai chữ ký, sai issuer, thiếu claim, không ký) để kiểm tra lớp bảo mật từ chối đúng cách.
 */
public final class TestJwt {

    public static final String SECRET = "test-secret-key-for-unit-tests-only-0123456789";
    private static final String OTHER_SECRET = "another-secret-key-that-attackers-might-use-987654";

    private TestJwt() {
    }

    public static String member() {
        return builder(Instant.now()).compact();
    }

    public static String admin() {
        return builder(Instant.now()).claim("role", "SYSTEM_ADMIN").compact();
    }

    /** Token của một người dùng cụ thể, dùng cho test quyền sở hữu và múi giờ. */
    public static String memberOf(long userId, String timezoneIana) {
        return builder(Instant.now()).subject(String.valueOf(userId)).claim("tz", timezoneIana).compact();
    }

    public static String adminOf(long userId) {
        return builder(Instant.now()).subject(String.valueOf(userId)).claim("role", "SYSTEM_ADMIN").compact();
    }

    public static String expired() {
        return builder(Instant.now().minus(Duration.ofHours(1))).compact();
    }

    public static String expiredAdmin() {
        return builder(Instant.now().minus(Duration.ofHours(1))).claim("role", "SYSTEM_ADMIN").compact();
    }

    /** Ký bằng khoá khác: giả mạo token. */
    public static String signedWithOtherKey() {
        return builder(Instant.now(), OTHER_SECRET).compact();
    }

    /** Vừa giả mạo vừa hết hạn: phải báo UNAUTHORIZED, không được báo TOKEN_EXPIRED. */
    public static String expiredAndSignedWithOtherKey() {
        return builder(Instant.now().minus(Duration.ofHours(1)), OTHER_SECRET).compact();
    }

    public static String wrongIssuer() {
        return builder(Instant.now()).issuer("someone-else").compact();
    }

    public static String withoutRole() {
        Instant now = Instant.now();
        return Jwts.builder()
                .issuer("habitarena")
                .subject("101")
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(Duration.ofMinutes(15))))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }

    public static String nonNumericSubject() {
        return builder(Instant.now()).subject("chien").compact();
    }

    /** Token không ký (alg = none): kiểu tấn công kinh điển, phải bị từ chối. */
    public static String unsigned() {
        Instant now = Instant.now();
        return Jwts.builder()
                .issuer("habitarena")
                .subject("101")
                .claim("email", "chien@habitarena.vn")
                .claim("role", "SYSTEM_ADMIN")
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(Duration.ofMinutes(15))))
                .compact();
    }

    private static JwtBuilder builder(Instant issuedAt) {
        return builder(issuedAt, SECRET);
    }

    private static JwtBuilder builder(Instant issuedAt, String secret) {
        return Jwts.builder()
                .issuer("habitarena")
                .subject("101")
                .claim("email", "chien@habitarena.vn")
                .claim("role", "MEMBER")
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(issuedAt.plus(Duration.ofMinutes(15))))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)));
    }
}
