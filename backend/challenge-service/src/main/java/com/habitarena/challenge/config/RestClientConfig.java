package com.habitarena.challenge.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;

/**
 * RestClient cho lời gọi service-to-service (không qua Gateway). Mỗi client tự gắn
 * X-Internal-Token và có timeout ngắn để một service chậm không làm treo service gọi nó.
 */
@Configuration
@EnableConfigurationProperties(InternalApiProperties.class)
public class RestClientConfig {

    static final String INTERNAL_TOKEN_HEADER = "X-Internal-Token";

    /** Gọi API nội bộ của auth-service, ví dụ GET /internal/users/summaries */
    @Bean
    RestClient authServiceClient(RestClient.Builder builder, InternalApiProperties props) {
        return internalClient(builder, props.services().get("auth"), props);
    }

    /** Gọi API nội bộ của habit-service, ví dụ GET /internal/habits/{habitId} */
    @Bean
    RestClient habitServiceClient(RestClient.Builder builder, InternalApiProperties props) {
        return internalClient(builder, props.services().get("habit"), props);
    }

    private static RestClient internalClient(RestClient.Builder builder, String baseUrl, InternalApiProperties props) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(props.timeout())
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(props.timeout());

        return builder.clone()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .defaultHeader(INTERNAL_TOKEN_HEADER, props.token())
                .build();
    }
}
