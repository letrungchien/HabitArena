package com.habitarena.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class GatewayRoutingTest {

    @Autowired
    private RouteLocator routeLocator;

    @Autowired
    private WebTestClient client;

    @Test
    void routesForAllServicesAreConfigured() {
        List<String> ids = routeLocator.getRoutes().map(Route::getId).collectList().block();
        assertThat(ids).containsExactlyInAnyOrder(
                "auth-service", "habit-service", "challenge-service", "challenge-service-websocket");
    }

    @Test
    void internalApisAreBlockedFromOutside() {
        // Bị chặn trước bước định tuyến, kể cả khi có token hợp lệ
        client.get().uri("/internal/users/summaries?ids=1").exchange().expectStatus().isUnauthorized();
        client.get().uri("/api/v1/internal/habits/1").header("Authorization", "Bearer " + JwtTestTokens.valid())
                .exchange().expectStatus().isForbidden();
    }

    @Test
    void knownPathIsForwardedToService() {
        // auth-service không chạy trong test → Gateway đã định tuyến nhưng không kết nối được (5xx),
        // khác với 404 của đường dẫn không có route.
        client.post().uri("/api/v1/auth/login").exchange().expectStatus().is5xxServerError();
        client.get().uri("/api/v1/unknown").header("Authorization", "Bearer " + JwtTestTokens.valid())
                .exchange().expectStatus().isNotFound();
    }
}
