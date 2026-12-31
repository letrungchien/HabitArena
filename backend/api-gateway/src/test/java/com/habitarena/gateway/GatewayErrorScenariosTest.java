package com.habitarena.gateway;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.util.Base64;
import java.util.stream.Stream;

/**
 * T020: Gateway từ chối token xấu ngay tại biên với đúng mã lỗi, trước khi request tới service.
 * (Service không chạy trong test: request lọt qua sẽ thành 5xx, nên 401/403 chứng tỏ đã bị chặn tại Gateway.)
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class GatewayErrorScenariosTest {

    @Autowired
    private WebTestClient client;

    static Stream<Arguments> badTokens() {
        return Stream.of(
                Arguments.of("ký bằng khoá khác", BadJwtTokens.signedWithOtherKey()),
                Arguments.of("không ký (alg none)", BadJwtTokens.unsigned()),
                Arguments.of("sai issuer", BadJwtTokens.wrongIssuer()),
                Arguments.of("thiếu role", BadJwtTokens.withoutRole()),
                Arguments.of("userId không phải số", BadJwtTokens.nonNumericSubject()),
                Arguments.of("hết hạn và giả mạo", BadJwtTokens.expiredAndSignedWithOtherKey()),
                Arguments.of("sửa payload thành admin", tamperedToAdmin()),
                Arguments.of("rỗng", ""));
    }

    @ParameterizedTest(name = "token {0} → 401 UNAUTHORIZED")
    @MethodSource("badTokens")
    void badTokenIsRejectedWithUnauthorized(String description, String token) {
        client.get().uri("/api/v1/habits").header("Authorization", "Bearer " + token)
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody()
                .jsonPath("$.success").isEqualTo(false)
                .jsonPath("$.error.code").isEqualTo("UNAUTHORIZED")
                .jsonPath("$.meta.correlationId").isNotEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Basic Y2hpZW46SGFiaXQyMDI2", "Bearer", "Token abc"})
    void wrongAuthorizationSchemeIsTreatedAsNotLoggedIn(String header) {
        client.get().uri("/api/v1/habits").header("Authorization", header)
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody().jsonPath("$.error.code").isEqualTo("UNAUTHORIZED");
    }

    @Test
    void expiredAdminTokenGets401TokenExpiredNotForbidden() {
        client.get().uri("/api/v1/admin/users").header("Authorization", "Bearer " + BadJwtTokens.expiredAdmin())
                .exchange()
                .expectStatus().isUnauthorized()
                .expectBody().jsonPath("$.error.code").isEqualTo("TOKEN_EXPIRED");
    }

    @Test
    void forgedAdminTokenCannotReachAdminApi() {
        client.get().uri("/api/v1/admin/users").header("Authorization", "Bearer " + tamperedToAdmin())
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void errorResponseKeepsClientCorrelationId() {
        client.get().uri("/api/v1/habits").header("X-Correlation-Id", "t020-corr")
                .exchange()
                .expectStatus().isUnauthorized()
                .expectHeader().valueEquals("X-Correlation-Id", "t020-corr")
                .expectBody().jsonPath("$.meta.correlationId").isEqualTo("t020-corr");
    }

    /** Đổi role MEMBER → SYSTEM_ADMIN trong payload nhưng giữ chữ ký cũ. */
    private static String tamperedToAdmin() {
        String[] parts = BadJwtTokens.member().split("\\.");
        String payload = new String(Base64.getUrlDecoder().decode(parts[1])).replace("MEMBER", "SYSTEM_ADMIN");
        return parts[0] + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(payload.getBytes())
                + "." + parts[2];
    }
}
