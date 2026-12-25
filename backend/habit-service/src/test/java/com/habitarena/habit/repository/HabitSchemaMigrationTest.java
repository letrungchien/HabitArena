package com.habitarena.habit.repository;

import com.habitarena.habit.MySqlContainerConfig;
import com.habitarena.habit.entity.Category;
import com.habitarena.habit.entity.FrequencyType;
import com.habitarena.habit.entity.Habit;
import com.habitarena.habit.entity.HabitSchedule;
import com.habitarena.habit.entity.HabitStatus;
import com.habitarena.habit.entity.Weekday;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * T026, T035: chạy Flyway trên MySQL thật, Hibernate validate entity khớp bảng, và các ràng buộc trong ERD
 * được chặn ở tầng database. Máy không có Docker thì test tự bỏ qua.
 */
@SpringBootTest
@Import(MySqlContainerConfig.class)
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("it")
@Transactional
class HabitSchemaMigrationTest {

    private static final LocalDate START = LocalDate.of(2026, 12, 21);

    @Autowired
    private CategoryRepository categoryRepository;
    @Autowired
    private HabitRepository habitRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private EntityManager entityManager;

    @Test
    void seedsFiveActiveCategories() {
        assertThat(categoryRepository.findByActiveTrueOrderById())
                .extracting(Category::getSlug)
                .containsExactly("suc-khoe-the-chat", "hoc-tap-doc-sach", "nang-suat-cong-viec",
                        "tinh-than-thien-dinh", "ngoai-ngu-ky-nang");
    }

    @Test
    void savesHabitTogetherWithSchedule() {
        Long id = saveHabit().getId();
        entityManager.clear();

        Habit saved = habitRepository.findWithDetailsById(id).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(HabitStatus.ACTIVE);
        assertThat(saved.getCurrentStreak()).isZero();
        assertThat(saved.getBestStreak()).isZero();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getSchedule().getDaysOfWeek()).containsExactly(Weekday.MON, Weekday.SUN);
        assertThat(saved.getSchedule().getStartDate()).isEqualTo(START);
        assertThat(saved.getSchedule().getEndDate()).isNull();

        // Đọc thẳng DB: bitmask đúng và ngày không bị lệch do múi giờ của máy chạy
        var row = jdbcTemplate.queryForMap(
                "SELECT days_of_week_mask AS mask, CAST(start_date AS CHAR) AS start_date "
                        + "FROM habit_schedules WHERE habit_id = ?", id);
        assertThat(((Number) row.get("mask")).intValue()).isEqualTo(65);
        assertThat(row.get("start_date")).isEqualTo("2026-12-21");
    }

    @Test
    void deletingHabitRemovesItsSchedule() {
        Long id = saveHabit().getId();
        jdbcTemplate.update("DELETE FROM habits WHERE id = ?", id);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM habit_schedules WHERE habit_id = ?", Integer.class, id)).isZero();
    }

    @Test
    void categoryInUseCannotBeDeleted() {
        Habit habit = saveHabit();
        assertThatThrownBy(() -> jdbcTemplate.update("DELETE FROM categories WHERE id = ?",
                habit.getCategory().getId())).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void habitHasOnlyOneSchedule() {
        Long id = saveHabit().getId();
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO habit_schedules (habit_id, start_date) VALUES (?, '2026-12-21')", id))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "UPDATE habits SET target_value = 0 WHERE id = ?",
            "UPDATE habits SET status = 'DELETED' WHERE id = ?",
            "UPDATE habit_schedules SET days_of_week_mask = 0 WHERE habit_id = ?",
            "UPDATE habit_schedules SET frequency_type = 'MONTHLY' WHERE habit_id = ?",
            "UPDATE habit_schedules SET end_date = '2026-12-20' WHERE habit_id = ?",
    })
    void checkConstraintsRejectInvalidData(String sql) {
        Long id = saveHabit().getId();
        assertThatThrownBy(() -> jdbcTemplate.update(sql, id))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("Check constraint");
    }

    @Test
    void deletingHabitRemovesItsSessions() {
        Long id = saveHabit().getId();
        insertSession(id, "COMPLETED");
        insertSession(id, "RUNNING");
        jdbcTemplate.update("DELETE FROM habits WHERE id = ?", id);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM habit_sessions WHERE habit_id = ?", Integer.class, id)).isZero();
    }

    @Test
    void habitHasAtMostOneOpenSession() {
        Long id = saveHabit().getId();
        insertSession(id, "COMPLETED");
        insertSession(id, "CANCELLED");
        insertSession(id, "PAUSED");
        assertThatThrownBy(() -> insertSession(id, "RUNNING"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uk_habit_sessions_active");

        // Đóng phiên thì nhả khoá, mở phiên mới được
        jdbcTemplate.update("UPDATE habit_sessions SET status = 'EXPIRED' WHERE habit_id = ? AND status = 'PAUSED'", id);
        insertSession(id, "RUNNING");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "UPDATE habit_sessions SET status = 'STOPPED' WHERE habit_id = ?",
            "UPDATE habit_sessions SET accumulated_sec = -1 WHERE habit_id = ?",
    })
    void sessionCheckConstraintsRejectInvalidData(String sql) {
        Long id = saveHabit().getId();
        insertSession(id, "RUNNING");
        assertThatThrownBy(() -> jdbcTemplate.update(sql, id))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("Check constraint");
    }

    private void insertSession(Long habitId, String status) {
        jdbcTemplate.update("INSERT INTO habit_sessions (habit_id, user_id, status, started_at, expires_at) "
                + "VALUES (?, 101, ?, '2026-12-28 02:00:00', '2026-12-28 06:00:00')", habitId, status);
    }

    private Habit saveHabit() {
        Category category = categoryRepository.findByActiveTrueOrderById().get(0);
        return habitRepository.saveAndFlush(new Habit(101L, category, "Chạy bộ", "km", 5,
                new HabitSchedule(FrequencyType.CUSTOM, List.of(Weekday.SUN, Weekday.MON), START, null)));
    }
}
