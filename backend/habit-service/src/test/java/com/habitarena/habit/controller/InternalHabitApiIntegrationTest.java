package com.habitarena.habit.controller;

import com.habitarena.habit.MySqlContainerConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** T054: API nội bộ kiểm tra thói quen gắn với thử thách, trên MySQL thật. Không có Docker thì tự bỏ qua. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(MySqlContainerConfig.class)
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("it")
class InternalHabitApiIntegrationTest {

    private static final long OWNER = 700_001;

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void returnsStatusToTheOwnerOnly() throws Exception {
        for (String habitStatus : new String[]{"ACTIVE", "PAUSED", "ARCHIVED"}) {
            long id = insertHabit(habitStatus);
            habit(id, String.valueOf(OWNER)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.id").value(id))
                    .andExpect(jsonPath("$.data.status").value(habitStatus));
            habit(id, String.valueOf(OWNER + 1)).andExpect(status().isNotFound());
        }
        habit(999_999_999, String.valueOf(OWNER)).andExpect(status().isNotFound());
        habit(1, "abc").andExpect(status().isBadRequest());
    }

    @Test
    void requiresInternalToken() throws Exception {
        mockMvc.perform(get("/internal/habits/1").param("userId", "1")).andExpect(status().isForbidden());
    }

    private ResultActions habit(long id, String userId) throws Exception {
        return mockMvc.perform(get("/internal/habits/" + id).param("userId", userId)
                .header("X-Internal-Token", "test-internal-token"));
    }

    private long insertHabit(String habitStatus) {
        jdbcTemplate.update("INSERT INTO habits (user_id, category_id, title, unit, target_value, status) "
                + "VALUES (?, 1, 'Đọc sách', 'phút', 30, ?)", OWNER, habitStatus);
        long id = jdbcTemplate.queryForObject("SELECT MAX(id) FROM habits WHERE user_id = ?", Long.class, OWNER);
        jdbcTemplate.update("INSERT INTO habit_schedules (habit_id, frequency_type, start_date) "
                + "VALUES (?, 'DAILY', '2026-12-01')", id);
        return id;
    }
}
