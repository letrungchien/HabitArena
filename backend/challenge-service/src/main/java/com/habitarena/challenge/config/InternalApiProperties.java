package com.habitarena.challenge.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.Map;

/**
 * Cấu hình gọi REST nội bộ giữa các service (habitarena.internal.* trong application.yml).
 *
 * @param token    secret dùng chung, gửi trong header X-Internal-Token
 * @param timeout  thời gian chờ tối đa mỗi lời gọi (T003: 2 giây), quá hạn thì trả 503
 * @param services địa chỉ gốc của service đích, ví dụ auth → http://localhost:8081
 */
@ConfigurationProperties(prefix = "habitarena.internal")
public record InternalApiProperties(String token, Duration timeout, Map<String, String> services) {

    public InternalApiProperties {
        token = token == null ? "" : token;
        timeout = timeout == null ? Duration.ofSeconds(2) : timeout;
        services = services == null ? Map.of() : Map.copyOf(services);
    }
}
