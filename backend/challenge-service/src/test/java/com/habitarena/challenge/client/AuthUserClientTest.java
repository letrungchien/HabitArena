package com.habitarena.challenge.client;

import com.habitarena.challenge.client.AuthUserClient.UserSummary;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class AuthUserClientTest {

    private static final String URL = "http://auth/internal/users/summaries?ids=101&ids=102";

    private final RestClient.Builder builder = RestClient.builder().baseUrl("http://auth");
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final AuthUserClient client = new AuthUserClient(builder.build());

    @Test
    void readsUsersFromEnvelope() {
        server.expect(requestTo(URL)).andRespond(withSuccess("""
                {"success": true, "data": [{"userId": 101, "displayName": "Minh Anh", "avatarUrl": null}],
                 "meta": {"timestampUtc": "2026-12-29T14:00:00Z", "correlationId": "abc"}}
                """, MediaType.APPLICATION_JSON));
        assertThat(client.findSummaries(List.of(101L, 102L)))
                .containsExactly(new UserSummary(101L, "Minh Anh", null));
    }

    @Test
    void serverErrorIsReported() {
        server.expect(requestTo(URL)).andRespond(withServerError());
        assertThatThrownBy(() -> client.findSummaries(List.of(101L, 102L))).isInstanceOf(RestClientException.class);
    }
}
