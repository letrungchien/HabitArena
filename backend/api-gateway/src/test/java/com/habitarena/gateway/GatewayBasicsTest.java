package com.habitarena.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class GatewayBasicsTest {

    @Autowired
    private WebTestClient client;

    @Test
    void healthIsPublicAndUp() {
        client.get().uri("/actuator/health").exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.status").isEqualTo("UP");
    }

    @Test
    void corsAllowsFrontendOrigin() {
        client.options().uri("/api/v1/auth/login")
                .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                .exchange()
                .expectStatus().isOk()
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:3000");
    }

    @Test
    void corsRejectsOtherOrigins() {
        client.options().uri("/api/v1/auth/login")
                .header(HttpHeaders.ORIGIN, "http://evil.example")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                .exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void generatesCorrelationIdWhenMissing() {
        client.get().uri("/actuator/health").exchange()
                .expectHeader().exists("X-Correlation-Id");
    }

    @Test
    void keepsCorrelationIdFromClient() {
        client.get().uri("/actuator/health").header("X-Correlation-Id", "9f2a1c3d-5b7e-4f10")
                .exchange()
                .expectHeader().valueEquals("X-Correlation-Id", "9f2a1c3d-5b7e-4f10");
    }
}
