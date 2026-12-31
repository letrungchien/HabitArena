package com.habitarena.auth.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitarena.auth.MySqlContainerConfig;
import com.habitarena.auth.repository.UserProfileRepository;
import org.junit.jupiter.api.BeforeEach;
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

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * T022–T024: xem/cập nhật hồ sơ trên MySQL thật.
 * Hai người dùng A và B: mỗi người chỉ đọc và sửa được hồ sơ của mình.
 * Máy không có Docker thì test tự bỏ qua (CI có Docker nên luôn chạy).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(MySqlContainerConfig.class)
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("it")
class ProfileApiIntegrationTest {

    private static final String ME = "/api/v1/profile/me";
    private static final String PASSWORD = "Habit2026";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private UserProfileRepository profileRepository;

    private String emailA;
    private String tokenA;
    private Long userIdA;
    private String tokenB;
    private Long userIdB;

    @BeforeEach
    void registerTwoUsers() throws Exception {
        emailA = uniqueEmail("a");
        JsonNode a = register(emailA, "Người dùng A");
        tokenA = a.at("/data/accessToken").asText();
        userIdA = a.at("/data/user/id").asLong();

        JsonNode b = register(uniqueEmail("b"), "Người dùng B");
        tokenB = b.at("/data/accessToken").asText();
        userIdB = b.at("/data/user/id").asLong();
    }

    @Test
    void newUserSeesDefaultProfile() throws Exception {
        mockMvc.perform(get(ME).header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId").value(userIdA))
                .andExpect(jsonPath("$.data.email").value(emailA))
                .andExpect(jsonPath("$.data.role").value("MEMBER"))
                .andExpect(jsonPath("$.data.displayName").value("Người dùng A"))
                .andExpect(jsonPath("$.data.avatarUrl").doesNotExist())
                .andExpect(jsonPath("$.data.timezoneIana").value("Asia/Ho_Chi_Minh"))
                .andExpect(jsonPath("$.data.reminderEnabled").value(true))
                .andExpect(jsonPath("$.data.reminderHour").value(21))
                .andExpect(jsonPath("$.data.privacyLevel").value("FRIENDS"))
                .andExpect(jsonPath("$.data.updatedAt").exists());
    }

    @Test
    void updateIsSavedAndReturnedOnNextRead() throws Exception {
        Instant before = Instant.parse(body(getProfile(tokenA)).at("/data/updatedAt").asText());

        Map<String, Object> update = validUpdate();
        update.put("displayName", "  Lê Trung Chiến  ");
        update.put("avatarUrl", "https://cdn.habitarena.vn/avatar/chien.png");
        update.put("timezoneIana", "Asia/Tokyo");
        update.put("reminderEnabled", false);
        update.put("reminderHour", 6);
        update.put("privacyLevel", "PRIVATE");
        putProfile(tokenA, update)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.displayName").value("Lê Trung Chiến"))
                .andExpect(jsonPath("$.data.timezoneIana").value("Asia/Tokyo"))
                .andExpect(jsonPath("$.data.privacyLevel").value("PRIVATE"));

        JsonNode after = body(getProfile(tokenA)).at("/data");
        assertThat(after.at("/displayName").asText()).isEqualTo("Lê Trung Chiến");
        assertThat(after.at("/avatarUrl").asText()).isEqualTo("https://cdn.habitarena.vn/avatar/chien.png");
        assertThat(after.at("/timezoneIana").asText()).isEqualTo("Asia/Tokyo");
        assertThat(after.at("/reminderEnabled").asBoolean()).isFalse();
        assertThat(after.at("/reminderHour").asInt()).isEqualTo(6);
        assertThat(after.at("/privacyLevel").asText()).isEqualTo("PRIVATE");
        assertThat(Instant.parse(after.at("/updatedAt").asText())).isAfterOrEqualTo(before);

        // Kiểm tra thẳng trong DB
        var saved = profileRepository.findByUserId(userIdA).orElseThrow();
        assertThat(saved.getTimezoneIana()).isEqualTo("Asia/Tokyo");
        assertThat(saved.getPrivacyLevel().name()).isEqualTo("PRIVATE");
    }

    @Test
    void updatingOwnProfileNeverTouchesAnotherUser() throws Exception {
        Map<String, Object> update = validUpdate();
        update.put("displayName", "A đã đổi tên");
        update.put("timezoneIana", "Europe/London");
        update.put("userId", userIdB); // cố tình gửi id của B: phải bị bỏ qua
        putProfile(tokenA, update)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId").value(userIdA));

        mockMvc.perform(get(ME).header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userId").value(userIdB))
                .andExpect(jsonPath("$.data.displayName").value("Người dùng B"))
                .andExpect(jsonPath("$.data.timezoneIana").value("Asia/Ho_Chi_Minh"));
    }

    @Test
    void newDisplayNameAppearsInNextLogin() throws Exception {
        Map<String, Object> update = validUpdate();
        update.put("displayName", "Tên mới");
        putProfile(tokenA, update).andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", emailA, "password", PASSWORD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.user.displayName").value("Tên mới"));
    }

    @Test
    void nonIanaTimezoneIsRejectedAndNothingChanges() throws Exception {
        for (String tz : new String[]{"GMT+7", "abc", "+07:00"}) {
            Map<String, Object> update = validUpdate();
            update.put("displayName", "Không được lưu");
            update.put("timezoneIana", tz);
            putProfile(tokenA, update)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("INVALID_TIMEZONE"));
        }
        mockMvc.perform(get(ME).header("Authorization", "Bearer " + tokenA))
                .andExpect(jsonPath("$.data.displayName").value("Người dùng A"))
                .andExpect(jsonPath("$.data.timezoneIana").value("Asia/Ho_Chi_Minh"));
    }

    @Test
    void oldBrowserZoneNameIsStoredAsCanonicalName() throws Exception {
        Map<String, Object> update = validUpdate();
        update.put("timezoneIana", "Asia/Saigon");
        putProfile(tokenA, update)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.timezoneIana").value("Asia/Ho_Chi_Minh"));
    }

    @Test
    void blankAvatarRemovesAvatar() throws Exception {
        Map<String, Object> update = validUpdate();
        update.put("avatarUrl", "https://cdn.habitarena.vn/a.png");
        putProfile(tokenA, update).andExpect(status().isOk());

        update.put("avatarUrl", "");
        putProfile(tokenA, update)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.avatarUrl").doesNotExist());
    }

    @Test
    void invalidPrivacyLevelIsRejected() throws Exception {
        Map<String, Object> update = validUpdate();
        update.put("privacyLevel", "EVERYONE");
        putProfile(tokenA, update)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.details[0].field").value("privacyLevel"));
    }

    @Test
    void registerAlsoRejectsGmtOffset() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", uniqueEmail("tz"),
                                "password", PASSWORD, "displayName", "Chiến", "timezoneIana", "GMT+7"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_TIMEZONE"));
    }

    private static Map<String, Object> validUpdate() {
        Map<String, Object> body = new HashMap<>();
        body.put("displayName", "Người dùng A");
        body.put("avatarUrl", null);
        body.put("timezoneIana", "Asia/Ho_Chi_Minh");
        body.put("reminderEnabled", true);
        body.put("reminderHour", 21);
        body.put("privacyLevel", "FRIENDS");
        return body;
    }

    private ResultActions putProfile(String token, Map<String, Object> body) throws Exception {
        return mockMvc.perform(put(ME).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
    }

    private ResultActions getProfile(String token) throws Exception {
        return mockMvc.perform(get(ME).header("Authorization", "Bearer " + token)).andExpect(status().isOk());
    }

    private JsonNode register(String email, String displayName) throws Exception {
        return body(mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("email", email, "password", PASSWORD, "displayName", displayName))))
                .andExpect(status().isCreated()));
    }

    private JsonNode body(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private static String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@habitarena.vn";
    }
}
