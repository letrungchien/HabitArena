package com.habitarena.gateway;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * T029: lỗi phát sinh tại Gateway phải theo ErrorResponse của contract, còn lỗi do service trả về
 * thì giữ nguyên. auth-service không chạy (application-test.yml), habit-service là server giả lập.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "GATEWAY_RESPONSE_TIMEOUT=500ms")
@ActiveProfiles("test")
class GatewayUnavailableServiceTest {

    private static final String CONFLICT_BODY =
            "{\"success\":false,\"error\":{\"code\":\"HABIT_ARCHIVED\",\"message\":\"Thói quen đã được lưu trữ.\"}}";

    private static final ExecutorService EXECUTOR = Executors.newCachedThreadPool();
    private static final HttpServer HABIT = startHabitService();

    @DynamicPropertySource
    static void serviceUris(DynamicPropertyRegistry registry) {
        registry.add("HABIT_SERVICE_URI", () -> "http://localhost:" + HABIT.getAddress().getPort());
    }

    @Autowired
    private WebTestClient client;

    @AfterAll
    static void stop() {
        HABIT.stop(0);
        EXECUTOR.shutdownNow();
    }

    @Test
    void stoppedServiceReturns503InContractFormat() {
        client.post().uri("/api/v1/auth/login")
                .header("X-Correlation-Id", "t029-down")
                .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                .exchange()
                .expectStatus().isEqualTo(503)
                .expectHeader().contentType(MediaType.APPLICATION_JSON)
                .expectHeader().valueEquals("X-Correlation-Id", "t029-down")
                // Thiếu header CORS thì trình duyệt giấu nội dung lỗi, frontend chỉ thấy "mất mạng"
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:3000")
                .expectBody()
                .jsonPath("$.success").isEqualTo(false)
                .jsonPath("$.error.code").isEqualTo("SERVICE_UNAVAILABLE")
                .jsonPath("$.error.message").isNotEmpty()
                .jsonPath("$.meta.correlationId").isEqualTo("t029-down");
    }

    @Test
    void slowServiceReturns503AfterTimeout() {
        client.get().uri("/api/v1/habits/slow")
                .header("Authorization", "Bearer " + JwtTestTokens.valid())
                .exchange()
                .expectStatus().isEqualTo(503)
                .expectBody().jsonPath("$.error.code").isEqualTo("SERVICE_UNAVAILABLE");
    }

    @Test
    void unknownPathReturns404InContractFormat() {
        client.get().uri("/api/v1/unknown")
                .header("Authorization", "Bearer " + JwtTestTokens.valid())
                .exchange()
                .expectStatus().isNotFound()
                .expectBody()
                .jsonPath("$.success").isEqualTo(false)
                .jsonPath("$.error.code").isEqualTo("RESOURCE_NOT_FOUND")
                .jsonPath("$.meta.correlationId").isNotEmpty();
    }

    @Test
    void errorFromServicePassesThroughUnchanged() {
        client.put().uri("/api/v1/habits/1")
                .header("Authorization", "Bearer " + JwtTestTokens.valid())
                .exchange()
                .expectStatus().isEqualTo(409)
                .expectBody(String.class).isEqualTo(CONFLICT_BODY);
    }

    private static HttpServer startHabitService() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.setExecutor(EXECUTOR);
            server.createContext("/api/v1/habits/slow", exchange -> {
                try {
                    Thread.sleep(3_000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                exchange.close();
            });
            server.createContext("/api/v1/habits/1", exchange -> {
                byte[] body = CONFLICT_BODY.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(409, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException("Không mở được cổng cho habit-service giả lập", e);
        }
    }
}
