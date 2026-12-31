package com.habitarena.challenge.client;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class HabitClientTest {

    private static final String URL = "http://habit/internal/habits/12?userId=101";

    private final RestClient.Builder builder = RestClient.builder().baseUrl("http://habit");
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final HabitClient client = new HabitClient(builder.build());

    @Test
    void onlyActiveHabitIsValid() {
        for (String status : new String[]{"ACTIVE", "PAUSED", "ARCHIVED"}) {
            server.reset();
            server.expect(requestTo(URL)).andRespond(withSuccess("""
                    {"success": true, "data": {"id": 12, "title": "Đọc sách", "status": "%s"}, "meta": {}}
                    """.formatted(status), MediaType.APPLICATION_JSON));
            assertThat(client.isActiveHabitOf(12, 101)).isEqualTo("ACTIVE".equals(status));
        }
    }

    @Test
    void missingOrForeignHabitIsInvalid() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.NOT_FOUND));
        assertThat(client.isActiveHabitOf(12, 101)).isFalse();
    }

    @Test
    void otherErrorsAreReported() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.FORBIDDEN));
        assertThatThrownBy(() -> client.isActiveHabitOf(12, 101)).isInstanceOf(RestClientException.class);
    }
}
