package com.habitarena.challenge.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Cấu hình JWT (habitarena.jwt.* trong application.yml, lấy từ biến môi trường JWT_*).
 *
 * @param secret                 khoá HS256 dùng chung giữa các service, tối thiểu 32 byte (256 bit)
 * @param issuer                 giá trị claim "iss", service từ chối token không do HabitArena cấp
 * @param accessTokenExpiration  hạn access token (mặc định 15 phút)
 * @param refreshTokenExpiration hạn refresh token (mặc định 7 ngày)
 */
@ConfigurationProperties(prefix = "habitarena.jwt")
public record JwtProperties(String secret, String issuer, Duration accessTokenExpiration,
                            Duration refreshTokenExpiration) {

    public JwtProperties {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException(
                    "JWT_SECRET chưa cấu hình hoặc quá ngắn (cần ít nhất 32 ký tự). Tạo bằng: openssl rand -base64 48");
        }
        issuer = issuer == null ? "habitarena" : issuer;
        accessTokenExpiration = accessTokenExpiration == null ? Duration.ofMinutes(15) : accessTokenExpiration;
        refreshTokenExpiration = refreshTokenExpiration == null ? Duration.ofDays(7) : refreshTokenExpiration;
    }
}
