package com.habitarena.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class GatewayJwtTest {

    @Autowired
    private WebTestClient client;

    @Test
    void protectedApiWithoutTokenIsRejectedAtEdge() {
        client.get().uri("/api/v1/habits").exchange()
                .expectStatus().isUnauthorized()
                .expectBody().jsonPath("$.error.code").isEqualTo("UNAUTHORIZED")
                .jsonPath("$.meta.correlationId").isNotEmpty();
    }

    @Test
    void expiredTokenGetsTokenExpiredCode() {
        client.get().uri("/api/v1/habits").header("Authorization", "Bearer " + JwtTestTokens.expired())
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody().jsonPath("$.error.code").isEqualTo("TOKEN_EXPIRED");
    }

    @Test
    void garbageTokenIsRejected() {
        client.get().uri("/api/v1/habits").header("Authorization", "Bearer abc.def.ghi")
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody().jsonPath("$.error.code").isEqualTo("UNAUTHORIZED");
    }

    @Test
    void validTokenIsForwardedToService() {
        // habit-service không chạy trong test → đã qua bảo mật và được định tuyến (5xx), không phải 401
        client.get().uri("/api/v1/habits").header("Authorization", "Bearer " + JwtTestTokens.valid())
                .exchange()
                .expectStatus().is5xxServerError();
    }

    @Test
    void memberCannotCallAdminApis() {
        for (String path : new String[] {"/api/v1/admin/users", "/api/v1/admin/categories",
                "/api/v1/admin/challenges/1/leaderboard/reconcile"}) {
            client.get().uri(path).header("Authorization", "Bearer " + JwtTestTokens.valid())
                    .exchange()
                    .expectStatus().isForbidden()
                    .expectBody().jsonPath("$.error.code").isEqualTo("FORBIDDEN")
                    .jsonPath("$.meta.correlationId").isNotEmpty();
        }
    }

    @Test
    void adminApisWithoutTokenReturn401NotForbidden() {
        client.get().uri("/api/v1/admin/users").exchange()
                .expectStatus().isUnauthorized()
                .expectBody().jsonPath("$.error.code").isEqualTo("UNAUTHORIZED");
    }

    @Test
    void systemAdminPassesAdminCheck() {
        // auth-service không chạy trong test → đã qua phân quyền và được định tuyến (5xx), không phải 403
        client.get().uri("/api/v1/admin/users").header("Authorization", "Bearer " + JwtTestTokens.admin())
                .exchange()
                .expectStatus().is5xxServerError();
    }

    @Test
    void publicAuthEndpointsNeedNoToken() {
        client.post().uri("/api/v1/auth/register").exchange().expectStatus().is5xxServerError();
        client.post().uri("/api/v1/auth/refresh").exchange().expectStatus().is5xxServerError();
    }
}
