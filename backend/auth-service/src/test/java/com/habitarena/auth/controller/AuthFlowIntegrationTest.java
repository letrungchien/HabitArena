package com.habitarena.auth.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitarena.auth.MySqlContainerConfig;
import com.habitarena.auth.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Luồng xác thực đầy đủ trên MySQL thật: đăng ký → đăng nhập → refresh (xoay vòng) → đăng xuất.
 * Máy không có Docker thì test tự bỏ qua.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(MySqlContainerConfig.class)
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("it")
class AuthFlowIntegrationTest {

    private static final String PASSWORD = "Habit2026";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private UserRepository userRepository;

    @Test
    void registerReturnsTokensAndMemberRole() throws Exception {
        String email = uniqueEmail();
        register(email, PASSWORD, "Lê Trung Chiến")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.expiresIn").value(900))
                .andExpect(jsonPath("$.data.refreshExpiresIn").value(604800))
                .andExpect(jsonPath("$.data.user.email").value(email))
                .andExpect(jsonPath("$.data.user.role").value("MEMBER"))
                .andExpect(jsonPath("$.data.user.displayName").value("Lê Trung Chiến"))
                .andExpect(jsonPath("$.meta.correlationId").isNotEmpty());

        // Mật khẩu lưu dạng BCrypt, không lưu bản gốc
        String hash = userRepository.findByEmail(email).orElseThrow().getPasswordHash();
        assertThat(hash).startsWith("$2a$10$").doesNotContain(PASSWORD);
    }

    @Test
    void registerWithExistingEmailReturns409() throws Exception {
        String email = uniqueEmail();
        register(email, PASSWORD, "Người thứ nhất").andExpect(status().isCreated());
        register(email.toUpperCase(), PASSWORD, "Người thứ hai")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("EMAIL_ALREADY_EXISTS"));
    }

    @Test
    void registerWithInvalidDataReturnsFieldDetails() throws Exception {
        register("not-an-email", "short", "A")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.details[?(@.field == 'email')]").exists())
                .andExpect(jsonPath("$.error.details[?(@.field == 'password')]").exists())
                .andExpect(jsonPath("$.error.details[?(@.field == 'displayName')]").exists());
    }

    @Test
    void registerWithUnknownTimezoneReturns400() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json("email", uniqueEmail(), "password", PASSWORD,
                                "displayName", "Chiến", "timezoneIana", "Mars/Olympus")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_TIMEZONE"));
    }

    @Test
    void loginWithWrongPasswordOrUnknownEmailReturns401() throws Exception {
        String email = uniqueEmail();
        register(email, PASSWORD, "Chiến").andExpect(status().isCreated());

        login(email, "Wrong1234").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"));
        login(uniqueEmail(), PASSWORD).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void loginWithDisabledAccountReturns403() throws Exception {
        String email = uniqueEmail();
        register(email, PASSWORD, "Chiến").andExpect(status().isCreated());
        var user = userRepository.findByEmail(email).orElseThrow();
        user.setActive(false);
        userRepository.saveAndFlush(user);

        login(email, PASSWORD).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("ACCOUNT_DISABLED"));
    }

    @Test
    void refreshRotatesTokenAndOldTokenCannotBeReused() throws Exception {
        String email = uniqueEmail();
        register(email, PASSWORD, "Chiến").andExpect(status().isCreated());
        JsonNode tokens = body(login(email, PASSWORD).andExpect(status().isOk()));
        String oldRefresh = tokens.at("/data/refreshToken").asText();

        JsonNode refreshed = body(refresh(oldRefresh).andExpect(status().isOk()));
        String newRefresh = refreshed.at("/data/refreshToken").asText();
        assertThat(newRefresh).isNotEqualTo(oldRefresh);
        assertThat(refreshed.at("/data/accessToken").asText()).isNotBlank();

        refresh(oldRefresh).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("INVALID_REFRESH_TOKEN"));
        refresh(newRefresh).andExpect(status().isOk());
    }

    @Test
    void logoutRevokesRefreshToken() throws Exception {
        String email = uniqueEmail();
        JsonNode tokens = body(register(email, PASSWORD, "Chiến").andExpect(status().isCreated()));
        String access = tokens.at("/data/accessToken").asText();
        String refreshToken = tokens.at("/data/refreshToken").asText();

        // Không có access token → 401
        mockMvc.perform(post("/api/v1/auth/logout").contentType(MediaType.APPLICATION_JSON)
                        .content(json("refreshToken", refreshToken)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/logout").header("Authorization", "Bearer " + access)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json("refreshToken", refreshToken)))
                .andExpect(status().isNoContent());

        refresh(refreshToken).andExpect(status().isUnauthorized());
    }

    @Test
    void accessTokenIsAcceptedByProtectedEndpoints() throws Exception {
        JsonNode tokens = body(register(uniqueEmail(), PASSWORD, "Chiến").andExpect(status().isCreated()));
        String access = tokens.at("/data/accessToken").asText();

        // /profile/me làm ở task sau: có token hợp lệ thì qua bảo mật và nhận 404 thay vì 401
        mockMvc.perform(get("/api/v1/profile/me").header("Authorization", "Bearer " + access))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/profile/me")).andExpect(status().isUnauthorized());
    }

    private ResultActions register(String email, String password, String displayName) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(json("email", email, "password", password, "displayName", displayName)));
    }

    private ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json("email", email, "password", password)));
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content(json("refreshToken", refreshToken)));
    }

    private JsonNode body(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private String json(String... keyValues) throws Exception {
        var map = new java.util.LinkedHashMap<String, String>();
        for (int i = 0; i < keyValues.length; i += 2) {
            map.put(keyValues[i], keyValues[i + 1]);
        }
        return objectMapper.writeValueAsString(map);
    }

    private static String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@habitarena.vn";
    }
}
