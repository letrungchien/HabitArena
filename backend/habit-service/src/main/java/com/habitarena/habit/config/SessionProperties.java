package com.habitarena.habit.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Cấu hình phiên bấm giờ (habitarena.session.* trong application.yml).
 *
 * @param maxDuration thời lượng tối đa của một phiên tính từ lúc bắt đầu, quá mức này phiên thành EXPIRED
 */
@ConfigurationProperties(prefix = "habitarena.session")
public record SessionProperties(Duration maxDuration) {

    public SessionProperties {
        maxDuration = maxDuration == null ? Duration.ofHours(4) : maxDuration;
    }
}
