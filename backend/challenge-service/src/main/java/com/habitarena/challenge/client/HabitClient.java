package com.habitarena.challenge.client;

import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

/** Gọi API nội bộ /internal/habits của habit-service. Lỗi mạng hoặc HTTP ném RestClientException. */
@Component
public class HabitClient {

    private final RestClient habitServiceClient;

    public HabitClient(RestClient habitServiceClient) {
        this.habitServiceClient = habitServiceClient;
    }

    /** Thói quen có tồn tại, thuộc người này và đang ACTIVE không. */
    public boolean isActiveHabitOf(long habitId, long userId) {
        try {
            Response body = habitServiceClient.get()
                    .uri(uri -> uri.path("/internal/habits/{habitId}").queryParam("userId", userId).build(habitId))
                    .retrieve()
                    .body(Response.class);
            return body != null && body.data() != null && "ACTIVE".equals(body.data().status());
        } catch (HttpClientErrorException.NotFound ex) {
            return false;
        }
    }

    record Habit(String status) {
    }

    record Response(Habit data) {
    }
}
