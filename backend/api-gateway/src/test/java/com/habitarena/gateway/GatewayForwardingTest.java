package com.habitarena.gateway;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Kiểm tra Gateway chuyển request tới đúng service (T017).
 * Mỗi service phía sau được giả lập bằng một HTTP server nhỏ trên cổng ngẫu nhiên: server ghi lại
 * request nhận được và trả về tên service, nhờ đó test biết Gateway đã chuyển đến đâu và chuyển những gì.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class GatewayForwardingTest {

    private static final StubService AUTH = StubService.start("auth-service");
    private static final StubService HABIT = StubService.start("habit-service");
    private static final StubService CHALLENGE = StubService.start("challenge-service");

    @DynamicPropertySource
    static void serviceUris(DynamicPropertyRegistry registry) {
        registry.add("AUTH_SERVICE_URI", AUTH::uri);
        registry.add("HABIT_SERVICE_URI", HABIT::uri);
        registry.add("CHALLENGE_SERVICE_URI", CHALLENGE::uri);
    }

    @Autowired
    private WebTestClient client;

    @BeforeEach
    void clearRecordedRequests() {
        AUTH.received.clear();
        HABIT.received.clear();
        CHALLENGE.received.clear();
    }

    @AfterAll
    static void stopStubs() {
        AUTH.stop();
        HABIT.stop();
        CHALLENGE.stop();
    }

    @Test
    void loginIsForwardedToAuthServiceWithSamePathAndBody() throws Exception {
        String body = "{\"email\":\"chien@habitarena.vn\",\"password\":\"Habit2026\"}";
        client.post().uri("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body)
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("auth-service");

        Recorded request = AUTH.next();
        assertThat(request.method()).isEqualTo("POST");
        assertThat(request.path()).isEqualTo("/api/v1/auth/login");
        assertThat(request.body()).isEqualTo(body);
    }

    @Test
    void eachPathGroupGoesToItsOwnService() {
        Map<String, String> expected = Map.of(
                "/api/v1/profile/me", "auth-service",
                "/api/v1/habits", "habit-service",
                "/api/v1/categories", "habit-service",
                "/api/v1/sessions/5", "habit-service",
                "/api/v1/ai-coach/analysis", "habit-service",
                "/api/v1/challenges/7/leaderboard", "challenge-service",
                "/api/v1/notifications", "challenge-service");

        expected.forEach((path, service) -> client.get().uri(path)
                .header("Authorization", "Bearer " + JwtTestTokens.valid())
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo(service));
    }

    @Test
    void adminPathsAreForwardedForSystemAdmin() {
        Map<String, String> expected = Map.of(
                "/api/v1/admin/users", "auth-service",
                "/api/v1/admin/categories", "habit-service",
                "/api/v1/admin/challenges/7/leaderboard/reconcile", "challenge-service");

        expected.forEach((path, service) -> client.get().uri(path)
                .header("Authorization", "Bearer " + JwtTestTokens.admin())
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo(service));
    }

    @Test
    void forwardsAuthorizationQueryAndCorrelationId() throws Exception {
        String token = JwtTestTokens.valid();
        client.get().uri("/api/v1/habits?status=ACTIVE&page=0")
                .header("Authorization", "Bearer " + token)
                .header("X-Correlation-Id", "corr-t017")
                .exchange()
                .expectStatus().isOk()
                // Service cũng trả X-Correlation-Id; Gateway chỉ giữ một giá trị
                .expectHeader().valuesMatch("X-Correlation-Id", "corr-t017");

        Recorded request = HABIT.next();
        assertThat(request.path()).isEqualTo("/api/v1/habits?status=ACTIVE&page=0");
        // Service phía sau kiểm tra JWT lần hai nên cần nhận nguyên header Authorization
        assertThat(request.authorization()).isEqualTo("Bearer " + token);
        assertThat(request.correlationId()).isEqualTo("corr-t017");
    }

    @Test
    void createsCorrelationIdForServiceWhenClientSendsNone() throws Exception {
        client.get().uri("/api/v1/notifications")
                .header("Authorization", "Bearer " + JwtTestTokens.valid())
                .exchange()
                .expectStatus().isOk();

        assertThat(CHALLENGE.next().correlationId()).isNotBlank();
    }

    @Test
    void rejectedRequestsNeverReachServices() {
        client.get().uri("/api/v1/habits").exchange().expectStatus().isUnauthorized();
        client.get().uri("/api/v1/habits").header("Authorization", "Bearer " + JwtTestTokens.expired())
                .exchange().expectStatus().isUnauthorized();
        // MEMBER gọi API quản trị bị chặn ngay ở Gateway
        client.get().uri("/api/v1/admin/categories").header("Authorization", "Bearer " + JwtTestTokens.valid())
                .exchange().expectStatus().isForbidden();

        assertThat(HABIT.received).isEmpty();
    }

    // ------------------------------------------------------------------ stub service

    record Recorded(String method, String path, String authorization, String correlationId, String body) {
    }

    /** HTTP server giả lập một service: ghi lại request, trả 200 với nội dung là tên service. */
    static final class StubService {

        private final HttpServer server;
        final BlockingQueue<Recorded> received = new LinkedBlockingQueue<>();

        private StubService(String name) throws IOException {
            server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/", exchange -> handle(exchange, name));
            server.start();
        }

        static StubService start(String name) {
            try {
                return new StubService(name);
            } catch (IOException e) {
                throw new IllegalStateException("Không mở được cổng cho stub " + name, e);
            }
        }

        private void handle(HttpExchange exchange, String name) throws IOException {
            var headers = exchange.getRequestHeaders();
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            received.add(new Recorded(exchange.getRequestMethod(), exchange.getRequestURI().toString(),
                    headers.getFirst("Authorization"), headers.getFirst("X-Correlation-Id"), body));

            byte[] response = name.getBytes(StandardCharsets.UTF_8);
            String correlationId = headers.getFirst("X-Correlation-Id");
            if (correlationId != null) {
                exchange.getResponseHeaders().add("X-Correlation-Id", correlationId);
            }
            exchange.getResponseHeaders().add("Content-Type", "text/plain");
            exchange.sendResponseHeaders(200, response.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(response);
            }
        }

        String uri() {
            return "http://localhost:" + server.getAddress().getPort();
        }

        Recorded next() throws InterruptedException {
            Recorded request = received.poll(5, TimeUnit.SECONDS);
            assertThat(request).as("service phải nhận được request").isNotNull();
            return request;
        }

        void stop() {
            server.stop(0);
        }
    }
}
