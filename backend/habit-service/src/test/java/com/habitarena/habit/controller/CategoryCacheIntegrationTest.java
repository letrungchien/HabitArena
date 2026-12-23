package com.habitarena.habit.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitarena.habit.MySqlContainerConfig;
import com.habitarena.habit.RedisContainerConfig;
import com.habitarena.habit.support.TestJwt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * T034: cache danh mục trên MySQL và Redis thật. Test sửa thẳng MySQL để phân biệt
 * dữ liệu từ cache (tên cũ) và từ MySQL (tên mới). Không có Docker thì tự bỏ qua.
 */
@SpringBootTest(properties = "spring.cache.type=redis")
@AutoConfigureMockMvc
@Import({MySqlContainerConfig.class, RedisContainerConfig.class})
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("it")
class CategoryCacheIntegrationTest {

    private static final String KEY = "categories:active";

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

    @BeforeEach
    void emptyCache() {
        redis.delete(KEY);
    }

    @Test
    void firstReadIsMissAndSecondReadIsHit() throws Exception {
        JsonNode first = categories();
        assertThat(first).isNotEmpty();
        assertThat(redis.getExpire(KEY, TimeUnit.SECONDS)).isBetween(1801L, 3600L);

        renameFirstCategory("Tên mới 1");
        assertThat(categories()).isEqualTo(first);

        redis.delete(KEY);
        assertThat(categories().at("/0/name").asText()).isEqualTo("Tên mới 1");
    }

    @Test
    void redisOutageFallsBackToDatabase() throws Exception {
        categories();
        renameFirstCategory("Tên mới 2");
        var docker = redisContainer.getDockerClient();
        docker.pauseContainerCmd(redisContainer.getContainerId()).exec();
        try {
            assertThat(categories().at("/0/name").asText()).isEqualTo("Tên mới 2");
        } finally {
            docker.unpauseContainerCmd(redisContainer.getContainerId()).exec();
        }
    }

    private void renameFirstCategory(String name) {
        jdbcTemplate.update("UPDATE categories SET name = ? WHERE id = 1", name);
    }

    private JsonNode categories() throws Exception {
        String json = mockMvc.perform(get("/api/v1/categories")
                        .header("Authorization", "Bearer " + TestJwt.memberOf(1L, "Asia/Ho_Chi_Minh")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(json).at("/data");
    }
}
