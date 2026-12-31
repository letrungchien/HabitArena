package com.habitarena.gateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/** Cấu hình habitarena.cors.* trong application.yml. */
@ConfigurationProperties(prefix = "habitarena.cors")
public record CorsProperties(List<String> allowedOrigins) {

    public CorsProperties {
        allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
    }
}
