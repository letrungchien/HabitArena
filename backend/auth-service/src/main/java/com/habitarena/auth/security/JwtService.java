package com.habitarena.auth.security;

import com.habitarena.auth.config.JwtProperties;
import com.habitarena.auth.entity.User;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * Cấp access token JWT (HS256, hạn mặc định 15 phút). Chỉ auth-service cấp token;
 * Gateway và các service khác chỉ kiểm tra bằng {@link JwtVerifier} với cùng JWT_SECRET.
 * Claim: sub = userId, email, role, tz = múi giờ IANA (ADR-0004), iss = habitarena, jti = id ngẫu nhiên.
 */
@Service
public class JwtService {

    private final SecretKey key;
    private final JwtProperties properties;
    private final Clock clock;

    public JwtService(JwtProperties properties, Clock clock) {
        this.key = Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8));
        this.properties = properties;
        this.clock = clock;
    }

    public String createAccessToken(User user, String timezoneIana) {
        Instant now = clock.instant();
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .issuer(properties.issuer())
                .subject(String.valueOf(user.getId()))
                .claim("email", user.getEmail())
                .claim("role", user.getRole().getName().name())
                .claim("tz", timezoneIana)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(properties.accessTokenExpiration())))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    /** Số giây access token còn hiệu lực ngay sau khi cấp (trường expiresIn trong response). */
    public long accessTokenExpiresInSeconds() {
        return properties.accessTokenExpiration().toSeconds();
    }
}
