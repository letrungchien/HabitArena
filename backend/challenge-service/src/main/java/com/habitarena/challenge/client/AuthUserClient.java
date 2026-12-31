package com.habitarena.challenge.client;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Collection;
import java.util.List;

/** Gọi API nội bộ /internal/users của auth-service. Lỗi mạng hoặc HTTP ném RestClientException. */
@Component
public class AuthUserClient {

    private final RestClient authServiceClient;

    public AuthUserClient(RestClient authServiceClient) {
        this.authServiceClient = authServiceClient;
    }

    /** Tối đa 200 id mỗi lần; id không tồn tại thì không có trong kết quả. */
    public List<UserSummary> findSummaries(Collection<Long> userIds) {
        Response body = authServiceClient.get()
                .uri(uri -> uri.path("/internal/users/summaries").queryParam("ids", userIds).build())
                .retrieve()
                .body(Response.class);
        return body == null || body.data() == null ? List.of() : body.data();
    }

    public record UserSummary(Long userId, String displayName, String avatarUrl) {
    }

    record Response(List<UserSummary> data) {
    }
}
