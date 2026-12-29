package com.habitarena.challenge.security;

import com.habitarena.challenge.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.ZoneId;

/**
 * Kiểm tra chữ ký HS256, hạn dùng và issuer của access token.
 * Ném {@link io.jsonwebtoken.ExpiredJwtException} khi hết hạn, {@link JwtException} khi token sai.
 */
@Component
public class JwtVerifier {

    /** Dùng khi token cấp trước khi có claim tz, cùng giá trị mặc định với user_profiles. */
    private static final ZoneId DEFAULT_TIMEZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private final SecretKey key;
    private final String issuer;

    public JwtVerifier(JwtProperties properties) {
        this.key = Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8));
        this.issuer = properties.issuer();
    }

    public AuthenticatedUser verify(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .requireIssuer(issuer)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        String role = claims.get("role", String.class);
        String email = claims.get("email", String.class);
        if (claims.getSubject() == null || role == null) {
            throw new JwtException("Missing subject or role claim");
        }
        return new AuthenticatedUser(Long.valueOf(claims.getSubject()), email, role,
                timezoneOf(claims.get("tz", String.class)));
    }

    private static ZoneId timezoneOf(String tz) {
        if (tz == null) {
            return DEFAULT_TIMEZONE;
        }
        try {
            return ZoneId.of(tz);
        } catch (DateTimeException ex) {
            throw new JwtException("Invalid tz claim", ex);
        }
    }
}
