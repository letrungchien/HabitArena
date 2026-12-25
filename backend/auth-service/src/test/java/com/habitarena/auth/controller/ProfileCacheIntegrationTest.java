package com.habitarena.auth.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitarena.auth.MySqlContainerConfig;
import com.habitarena.auth.RedisContainerConfig;
import com.habitarena.auth.entity.RoleName;
import com.habitarena.auth.service.AdminUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * T034 / TC-03: cache hồ sơ trên MySQL và Redis thật.
 * Để biết dữ liệu trả về lấy từ đâu, test sửa thẳng MySQL (không qua API nên cache không bị xoá):
 * thấy tên cũ = cache hit, thấy tên mới = đọc từ MySQL. Không có Docker thì tự bỏ qua.
 */
@SpringBootTest(properties = "spring.cache.type=redis")
@AutoConfigureMockMvc
@Import({MySqlContainerConfig.class, RedisContainerConfig.class})
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("it")
class ProfileCacheIntegrationTest {

    private static final String ME = "/api/v1/profile/me";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private StringRedisTemplate redis;
    @Autowired
    private GenericContainer<?> redisContainer;
    @Autowired
    private AdminUserService adminUserService;

    private String token;
    private long userId;
    private String key;

    @BeforeEach
    void registerUser() throws Exception {
        JsonNode user = register();
        token = user.at("/data/accessToken").asText();
        userId = user.at("/data/user/id").asLong();
        key = "profile:" + userId;
    }

    @Test
    void firstReadIsMissAndSecondReadIsHit() throws Exception {
        assertThat(redis.hasKey(key)).isFalse();
        JsonNode first = profile(token);
        assertThat(redis.getExpire(key, TimeUnit.SECONDS)).isBetween(1L, 1800L);

        renameInDatabase("Tên mới trong MySQL");
        // Bản từ cache giống hệt bản từ MySQL ở mọi trường, kể cả thời gian và enum
        assertThat(profile(token)).isEqualTo(first);

        redis.delete(key);
        assertThat(profile(token).at("/displayName").asText()).isEqualTo("Tên mới trong MySQL");
    }

    @Test
    void updateRemovesKeyAndNextReadReturnsNewData() throws Exception {
        profile(token);
        update("Tên đã sửa", "Asia/Tokyo").andExpect(status().isOk());
        assertThat(redis.hasKey(key)).isFalse();

        JsonNode after = profile(token);
        assertThat(after.at("/displayName").asText()).isEqualTo("Tên đã sửa");
        assertThat(after.at("/timezoneIana").asText()).isEqualTo("Asia/Tokyo");
        assertThat(redis.hasKey(key)).isTrue();
    }

    @Test
    void roleChangeByAdminIsVisibleOnNextRead() throws Exception {
        assertThat(profile(token).at("/role").asText()).isEqualTo("MEMBER");
        adminUserService.changeRole(-1L, userId, RoleName.SYSTEM_ADMIN);
        assertThat(profile(token).at("/role").asText()).isEqualTo("SYSTEM_ADMIN");
    }

    @Test
    void eachUserHasOwnEntry() throws Exception {
        JsonNode other = register();
        profile(token);
        assertThat(profile(other.at("/data/accessToken").asText()).at("/userId").asLong())
                .isEqualTo(other.at("/data/user/id").asLong());
        assertThat(profile(token).at("/userId").asLong()).isEqualTo(userId);
    }

    @Test
    void unreadableEntryIsReplacedFromDatabase() throws Exception {
        redis.opsForValue().set(key, "không phải JSON");
        assertThat(profile(token).at("/userId").asLong()).isEqualTo(userId);
        assertThat(redis.opsForValue().get(key)).startsWith("{");
    }

    @Test
    void redisOutageFallsBackToDatabaseAndNeverServesOldDataAfterwards() throws Exception {
        profile(token);
        var docker = redisContainer.getDockerClient();
        docker.pauseContainerCmd(redisContainer.getContainerId()).exec();
        try {
            assertThat(profile(token).at("/userId").asLong()).isEqualTo(userId);
            update("Sửa lúc Redis treo", "Asia/Tokyo").andExpect(status().isOk());
            assertThat(profile(token).at("/displayName").asText()).isEqualTo("Sửa lúc Redis treo");
        } finally {
            docker.unpauseContainerCmd(redisContainer.getContainerId()).exec();
        }
        assertThat(profile(token).at("/displayName").asText()).isEqualTo("Sửa lúc Redis treo");
    }

    private void renameInDatabase(String displayName) {
        jdbcTemplate.update("UPDATE user_profiles SET display_name = ? WHERE user_id = ?", displayName, userId);
    }

    private JsonNode profile(String accessToken) throws Exception {
        return body(mockMvc.perform(get(ME).header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())).at("/data");
    }

    private ResultActions update(String displayName, String timezone) throws Exception {
        return mockMvc.perform(put(ME).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("displayName", displayName, "timezoneIana", timezone,
                        "reminderEnabled", true, "reminderHour", 21, "privacyLevel", "FRIENDS"))));
    }

    private JsonNode register() throws Exception {
        return body(mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email",
                                "cache-" + UUID.randomUUID() + "@habitarena.vn",
                                "password", "Habit2026", "displayName", "Người dùng"))))
                .andExpect(status().isCreated()));
    }

    private JsonNode body(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }
}
