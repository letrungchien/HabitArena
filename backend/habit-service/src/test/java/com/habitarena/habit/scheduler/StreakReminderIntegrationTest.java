package com.habitarena.habit.scheduler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitarena.habit.MySqlContainerConfig;
import com.habitarena.habit.client.AuthUserClient;
import com.habitarena.habit.client.AuthUserClient.ReminderCandidate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.ResourceAccessException;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;

/**
 * T046 (US-09.2, TC-13): job nhắc giữ chuỗi trên MySQL thật với đồng hồ giả. auth-service được giả lập.
 * Không có Docker thì tự bỏ qua.
 */
@SpringBootTest
@Import(MySqlContainerConfig.class)
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("it")
class StreakReminderIntegrationTest {

    private static final String VIETNAM = "Asia/Ho_Chi_Minh";
    private static final int EVERY_DAY = 127;
    private static final AtomicLong NEXT_USER_ID = new AtomicLong(90_000);

    @MockitoBean
    private Clock clock;
    @MockitoBean
    private AuthUserClient authUserClient;
    @Autowired
    private StreakReminderJob job;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private ObjectMapper objectMapper;

    private long userId;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("DELETE FROM outbox_events");
        userId = NEXT_USER_ID.incrementAndGet();
        // Thứ Hai 28/12/2026, 21:00 giờ Việt Nam
        setNow("2026-12-28T14:00:00.050Z");
        setCandidates(new ReminderCandidate(userId, VIETNAM));
    }

    @Test
    void writesReminderMatchingContract() throws Exception {
        long habit = insertHabit("Đọc sách 30 phút", EVERY_DAY, 6);
        insertCheckIn(habit, "2026-12-27", true);
        job.remindStreaksAtRisk();

        var row = jdbcTemplate.queryForMap("SELECT * FROM outbox_events");
        String eventId = "rem-" + userId + "-" + habit + "-2026-12-28";
        assertThat(row.get("event_id")).isEqualTo(eventId);
        assertThat(row.get("aggregate_type")).isEqualTo("STREAK_REMINDER");
        assertThat(row.get("aggregate_id")).isEqualTo(habit);
        assertThat(row.get("event_type")).isEqualTo("StreakAtRiskReminder");
        assertThat(row.get("payload_version")).isEqualTo("v1");
        assertThat(row.get("status")).isEqualTo("NEW");
        assertThat(objectMapper.readTree(row.get("payload_json").toString())).isEqualTo(objectMapper.readTree("""
                {"eventId": "%s", "eventType": "StreakAtRiskReminder", "payloadVersion": "v1",
                 "occurredAtUtc": "2026-12-28T14:00:00Z",
                 "payload": {"userId": %d, "habitId": %d, "habitTitle": "Đọc sách 30 phút",
                             "localDate": "2026-12-28", "timezoneIana": "Asia/Ho_Chi_Minh",
                             "currentStreak": 6, "hoursRemaining": 3}}
                """.formatted(eventId, userId, habit)));
    }

    @Test
    void runningAgainSameDayDoesNotDuplicateButNextDayRemindsAgain() {
        long habit = habitWithStreak();
        job.remindStreaksAtRisk();
        job.remindStreaksAtRisk();
        setNow("2026-12-28T14:30:00Z");
        job.remindStreaksAtRisk();
        assertThat(remindedHabits()).containsExactly(habit);

        insertCheckIn(habit, "2026-12-28", true);
        setNow("2026-12-29T14:00:00Z");
        job.remindStreaksAtRisk();
        assertThat(remindedHabits()).containsExactly(habit, habit);
    }

    @Test
    void overlappingRunsWriteOnlyOnce() throws Exception {
        List<Long> habits = List.of(habitWithStreak(), habitWithStreak(), habitWithStreak());
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            List<Future<?>> runs = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                runs.add(pool.submit(job::remindStreaksAtRisk));
            }
            for (Future<?> run : runs) {
                run.get();
            }
        } finally {
            pool.shutdownNow();
        }
        assertThat(remindedHabits()).containsExactlyInAnyOrderElementsOf(habits);
    }

    @Test
    void skipsHabitsThatAreNotAtRisk() {
        long checkedIn = habitWithStreak();
        insertCheckIn(checkedIn, "2026-12-28", true);
        long belowTarget = habitWithStreak();
        insertCheckIn(belowTarget, "2026-12-28", false);
        long paused = habitWithStreak();
        jdbcTemplate.update("UPDATE habits SET status = 'PAUSED' WHERE id = ?", paused);
        long notDueToday = insertHabit("Chủ nhật", 64, 3);
        insertCheckIn(notDueToday, "2026-12-27", true);
        insertHabit("Chưa có chuỗi", EVERY_DAY, 0);
        // Bỏ lỡ ngày 27: cột current_streak vẫn là 5 nhưng chuỗi đã đứt
        long broken = insertHabit("Đã đứt", EVERY_DAY, 5);
        insertCheckIn(broken, "2026-12-26", true);

        job.remindStreaksAtRisk();
        assertThat(remindedHabits()).isEmpty();
    }

    @Test
    void dayOffBeforeTodayKeepsStreakAtRisk() {
        // Lịch thứ Hai và thứ Sáu, lần gần nhất là thứ Sáu 25/12
        long habit = insertHabit("Chạy bộ", 1 | 16, 4);
        insertCheckIn(habit, "2026-12-25", true);
        job.remindStreaksAtRisk();
        assertThat(remindedHabits()).containsExactly(habit);
    }

    @Test
    void usesLocalDateOfEachUser() {
        // 23:30 ngày 28 ở New York, trong khi UTC đã sang ngày 29
        setNow("2026-12-29T04:30:00Z");
        setCandidates(new ReminderCandidate(userId, "America/New_York"));
        long habit = habitWithStreak();
        job.remindStreaksAtRisk();
        assertThat(jdbcTemplate.queryForMap("SELECT event_id, "
                + "CAST(payload_json->'$.payload.hoursRemaining' AS SIGNED) AS hours FROM outbox_events"))
                .containsEntry("event_id", "rem-" + userId + "-" + habit + "-2026-12-28")
                .containsEntry("hours", 1L);
    }

    @Test
    void failureOfOneUserDoesNotStopOthers() {
        long habit = habitWithStreak();
        setCandidates(new ReminderCandidate(1L, "Not/AZone"), new ReminderCandidate(userId, VIETNAM));
        job.remindStreaksAtRisk();
        assertThat(remindedHabits()).containsExactly(habit);
    }

    @Test
    void authServiceDownSkipsThisRunAndNextRunCatchesUp() {
        long habit = habitWithStreak();
        when(authUserClient.findReminderCandidates(any())).thenThrow(new ResourceAccessException("timeout"));
        job.remindStreaksAtRisk();
        assertThat(remindedHabits()).isEmpty();

        setNow("2026-12-28T14:30:00Z");
        reset(authUserClient);
        setCandidates(new ReminderCandidate(userId, VIETNAM));
        job.remindStreaksAtRisk();
        assertThat(remindedHabits()).containsExactly(habit);
    }

    @Test
    void outboxRejectsDuplicateEventIdAndUnknownStatus() {
        String insert = "INSERT INTO outbox_events (event_id, aggregate_type, aggregate_id, event_type, payload_json, "
                + "status) VALUES ('e-1', 'HABIT_CHECK_IN', 1, 'CheckInCompleted', '{}', ?)";
        assertThatThrownBy(() -> jdbcTemplate.update(insert, "SENT"))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("Check constraint");
        jdbcTemplate.update(insert, "NEW");
        assertThatThrownBy(() -> jdbcTemplate.update(insert, "NEW"))
                .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("uk_outbox_event_id");
    }

    private void setNow(String instant) {
        when(clock.instant()).thenReturn(Instant.parse(instant));
    }

    private void setCandidates(ReminderCandidate... candidates) {
        when(authUserClient.findReminderCandidates(any())).thenReturn(List.of(candidates));
    }

    private List<Long> remindedHabits() {
        return jdbcTemplate.queryForList("SELECT aggregate_id FROM outbox_events ORDER BY id", Long.class);
    }

    /** Lịch mỗi ngày, đạt mục tiêu ngày 27/12 nên chuỗi còn sống tới hết ngày 28. */
    private long habitWithStreak() {
        long id = insertHabit(UUID.randomUUID().toString(), EVERY_DAY, 3);
        insertCheckIn(id, "2026-12-27", true);
        return id;
    }

    private long insertHabit(String title, int daysMask, int streak) {
        jdbcTemplate.update("INSERT INTO habits (user_id, category_id, title, unit, target_value, current_streak, "
                + "best_streak) VALUES (?, 1, ?, 'phút', 30, ?, ?)", userId, title, streak, streak);
        Long id = jdbcTemplate.queryForObject("SELECT MAX(id) FROM habits WHERE user_id = ?", Long.class, userId);
        jdbcTemplate.update("INSERT INTO habit_schedules (habit_id, frequency_type, days_of_week_mask, start_date) "
                + "VALUES (?, 'CUSTOM', ?, '2026-12-01')", id, daysMask);
        return id;
    }

    private void insertCheckIn(long habitId, String localDate, boolean completed) {
        jdbcTemplate.update("INSERT INTO habit_check_ins (habit_id, user_id, local_date, achieved_value, is_completed) "
                + "VALUES (?, ?, ?, 30, ?)", habitId, userId, localDate, completed);
    }
}
