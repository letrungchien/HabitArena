package com.habitarena.habit.client;

import com.habitarena.habit.client.AuthUserClient.ReminderCandidate;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class AuthUserClientTest {

    private static final Instant AT = Instant.parse("2026-12-28T14:00:00Z");
    private static final String URL = "http://auth/internal/users/reminder-candidates?at=2026-12-28T14:00:00Z";

    private final RestClient.Builder builder = RestClient.builder().baseUrl("http://auth");
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final AuthUserClient client = new AuthUserClient(builder.build());

    @Test
    void readsCandidatesFromEnvelope() {
        server.expect(requestTo(URL)).andRespond(withSuccess("""
                {"success": true, "data": [{"userId": 101, "timezoneIana": "Asia/Ho_Chi_Minh"}],
                 "meta": {"timestampUtc": "2026-12-28T14:00:00Z", "correlationId": "abc"}}
                """, MediaType.APPLICATION_JSON));
        assertThat(client.findReminderCandidates(AT))
                .containsExactly(new ReminderCandidate(101L, "Asia/Ho_Chi_Minh"));
    }

    @Test
    void serverErrorIsReported() {
        server.expect(requestTo(URL)).andRespond(withServerError());
        assertThatThrownBy(() -> client.findReminderCandidates(AT)).isInstanceOf(RestClientException.class);
    }
}
