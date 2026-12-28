package com.habitarena.challenge.security;

import com.habitarena.challenge.support.MockDatabaseServices;
import com.habitarena.challenge.support.TestJwt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.stream.Stream;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * T020: challenge-service tự kiểm tra lại JWT (không tin hoàn toàn Gateway). Token xấu → 401 đúng mã lỗi,
 * kể cả khi ai đó gọi thẳng vào service, bỏ qua Gateway.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@MockDatabaseServices
class TokenErrorScenariosTest {

    private static final String API = "/api/v1/anything";

    @Autowired
    private MockMvc mockMvc;

    static Stream<Arguments> badTokens() {
        return Stream.of(
                Arguments.of("ký bằng khoá khác", TestJwt.signedWithOtherKey()),
                Arguments.of("không ký (alg none)", TestJwt.unsigned()),
                Arguments.of("sai issuer", TestJwt.wrongIssuer()),
                Arguments.of("thiếu role", TestJwt.withoutRole()),
                Arguments.of("userId không phải số", TestJwt.nonNumericSubject()),
                Arguments.of("hết hạn và giả mạo", TestJwt.expiredAndSignedWithOtherKey()));
    }

    @ParameterizedTest(name = "token {0} → 401 UNAUTHORIZED")
    @MethodSource("badTokens")
    void badTokenIsRejected(String description, String token) throws Exception {
        mockMvc.perform(get(API).header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.meta.correlationId").isNotEmpty());
    }

    @Test
    void expiredAdminTokenOnAdminApiGets401TokenExpiredNotForbidden() throws Exception {
        mockMvc.perform(get("/api/v1/admin/anything").header("Authorization", "Bearer " + TestJwt.expiredAdmin()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("TOKEN_EXPIRED"));
    }

    @Test
    void basicAuthIsNotAccepted() throws Exception {
        mockMvc.perform(get(API).header("Authorization", "Basic Y2hpZW46SGFiaXQyMDI2"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }
}
