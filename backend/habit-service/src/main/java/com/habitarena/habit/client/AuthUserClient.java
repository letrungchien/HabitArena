package com.habitarena.habit.client;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.List;

/** Gọi API nội bộ /internal/users của auth-service. Lỗi mạng hoặc HTTP ném RestClientException. */
@Component
public class AuthUserClient {

    private final RestClient authServiceClient;

    public AuthUserClient(RestClient authServiceClient) {
        this.authServiceClient = authServiceClient;
    }

    /** Người dùng bật nhắc và đang ở đúng giờ nhắc của họ tại thời điểm này. */
    public List<ReminderCandidate> findReminderCandidates(Instant at) {
        Response body = authServiceClient.get()
                .uri(uri -> uri.path("/internal/users/reminder-candidates").queryParam("at", at).build())
                .retrieve()
                .body(Response.class);
        return body == null || body.data() == null ? List.of() : body.data();
    }

    public record ReminderCandidate(Long userId, String timezoneIana) {
    }

    record Response(List<ReminderCandidate> data) {
    }
}
