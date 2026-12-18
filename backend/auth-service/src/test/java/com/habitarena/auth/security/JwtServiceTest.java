package com.habitarena.auth.security;

import com.habitarena.auth.config.JwtProperties;
import com.habitarena.auth.entity.Role;
import com.habitarena.auth.entity.RoleName;
import com.habitarena.auth.entity.User;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET = "test-secret-key-for-unit-tests-only-0123456789";
    private final JwtProperties props = new JwtProperties(SECRET, "habitarena", Duration.ofMinutes(15), Duration.ofDays(7));

    @Test
    void createdTokenCanBeVerified() {
        JwtService jwtService = new JwtService(props, Clock.systemUTC());
        String token = jwtService.createAccessToken(user(101L, RoleName.SYSTEM_ADMIN), "Asia/Tokyo");

        AuthenticatedUser parsed = new JwtVerifier(props).verify(token);

        assertThat(parsed.userId()).isEqualTo(101L);
        assertThat(parsed.email()).isEqualTo("chien@habitarena.vn");
        assertThat(parsed.role()).isEqualTo("SYSTEM_ADMIN");
        // habit-service đọc claim tz để tính "hôm nay" theo múi giờ người dùng (ADR-0004)
        String payload = new String(java.util.Base64.getUrlDecoder().decode(token.split("\\.")[1]));
        assertThat(payload).contains("\"tz\":\"Asia/Tokyo\"");
        assertThat(jwtService.accessTokenExpiresInSeconds()).isEqualTo(900);
    }

    @Test
    void expiredTokenIsRejected() {
        Clock past = Clock.fixed(Instant.now().minus(Duration.ofHours(1)), ZoneOffset.UTC);
        String token = new JwtService(props, past).createAccessToken(user(1L, RoleName.MEMBER), "Asia/Tokyo");

        assertThatThrownBy(() -> new JwtVerifier(props).verify(token)).isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        JwtProperties other = new JwtProperties("another-secret-key-that-is-long-enough-123", "habitarena",
                Duration.ofMinutes(15), Duration.ofDays(7));
        String token = new JwtService(other, Clock.systemUTC()).createAccessToken(user(1L, RoleName.MEMBER), "Asia/Tokyo");

        assertThatThrownBy(() -> new JwtVerifier(props).verify(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void shortSecretFailsFast() {
        assertThatThrownBy(() -> new JwtProperties("too-short", null, null, null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
    }

    private static User user(Long id, RoleName roleName) {
        Role role = org.springframework.beans.BeanUtils.instantiateClass(Role.class);
        ReflectionTestUtils.setField(role, "name", roleName);
        User user = new User(role, "chien@habitarena.vn", "hash");
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
