package com.habitarena.habit.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitarena.habit.MySqlContainerConfig;
import com.habitarena.habit.scheduler.SessionExpiryJob;
import com.habitarena.habit.support.TestJwt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * T036–T037 (TC-05, TC-06): API phiên bấm giờ trên MySQL thật với đồng hồ giả, gồm thời lượng qua nhiều lần
 * tạm dừng, phiên xung đột, phiên quá hạn và request sai. Không có Docker thì tự bỏ qua.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(MySqlContainerConfig.class)
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("it")
class SessionApiIntegrationTest {

    private static final String HABITS = "/api/v1/habits/";
    private static final String SESSIONS = "/api/v1/sessions/";
    private static final long FOUR_HOURS = 4 * 3600;
    private static final AtomicLong NEXT_USER_ID = new AtomicLong(50_000);

    @MockitoBean
    private Clock clock;
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private SessionExpiryJob expiryJob;

    private Instant now;
    private long ownerId;
    private String owner;
    private long habitId;

    @BeforeEach
    void setUp() {
        // Có phần lẻ giây như đồng hồ thật
        setNow(Instant.parse("2026-12-28T02:00:00.700Z"));
        ownerId = NEXT_USER_ID.incrementAndGet();
        owner = TestJwt.memberOf(ownerId, "Asia/Ho_Chi_Minh");
        habitId = insertHabit(ownerId);
    }

    // ---------------------------------------------------------------- Thời lượng (TC-05)

    @Test
    void startReturnsRunningSessionWithFourHourLimit() throws Exception {
        startSession(habitId).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.habitId").value(habitId))
                .andExpect(jsonPath("$.data.status").value("RUNNING"))
                .andExpect(jsonPath("$.data.startedAt").value("2026-12-28T02:00:00Z"))
                .andExpect(jsonPath("$.data.lastResumedAt").value("2026-12-28T02:00:00Z"))
                .andExpect(jsonPath("$.data.endedAt").value(nullValue()))
                .andExpect(jsonPath("$.data.elapsedSec").value(0))
                .andExpect(jsonPath("$.data.expiresAt").value("2026-12-28T06:00:00Z"));
    }

    @Test
    void durationExcludesPauseAndSurvivesReload() throws Exception {
        long id = start();
        advance(60);
        act(id, "pause").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAUSED"))
                .andExpect(jsonPath("$.data.accumulatedSec").value(60));
        advance(30);
        act(id, "resume").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RUNNING"))
                .andExpect(jsonPath("$.data.elapsedSec").value(60));
        advance(42);

        // Tải lại trang giữa chừng
        active(owner).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(id))
                .andExpect(jsonPath("$.data.accumulatedSec").value(60))
                .andExpect(jsonPath("$.data.elapsedSec").value(102))
                .andExpect(jsonPath("$.data.serverTimeUtc").value("2026-12-28T02:02:12Z"));
        advance(18);

        act(id, "finish").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.session.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.session.accumulatedSec").value(120))
                .andExpect(jsonPath("$.data.session.elapsedSec").value(120))
                .andExpect(jsonPath("$.data.session.endedAt").value("2026-12-28T02:02:30Z"));
        assertThat(accumulated(id)).isEqualTo(120);
        active(owner).andExpect(status().isNoContent()).andExpect(content().string(""));
    }

    @Test
    void manyPausesDoNotDrift() throws Exception {
        long id = start();
        for (int i = 0; i < 20; i++) {
            advance(7);
            act(id, "pause").andExpect(status().isOk());
            advance(13);
            act(id, "resume").andExpect(status().isOk());
        }
        advance(5);
        act(id, "finish").andExpect(jsonPath("$.data.session.accumulatedSec").value(145));
        assertThat(accumulated(id)).isEqualTo(145);
    }

    @Test
    void finishWhilePausedKeepsConfirmedTime() throws Exception {
        long id = start();
        advance(90);
        act(id, "pause");
        advance(600);
        act(id, "finish").andExpect(jsonPath("$.data.session.accumulatedSec").value(90));
    }

    // ---------------------------------------------------------------- Xung đột (TC-06)

    @Test
    void secondStartConflictsWhileRunningOrPaused() throws Exception {
        long id = start();
        expectConflict(startSession(habitId), id);
        act(id, "pause");
        expectConflict(startSession(habitId), id);

        // Thói quen khác vẫn bấm giờ được
        startSession(insertHabit(ownerId)).andExpect(status().isCreated());

        act(id, "finish").andExpect(status().isOk());
        startSession(habitId).andExpect(status().isCreated());
    }

    @Test
    void concurrentStartsCreateExactlyOneSession() throws Exception {
        assertThat(inParallel(8, () -> startSession(habitId)))
                .containsOnlyOnce(201).filteredOn(code -> code != 201).hasSize(7).containsOnly(409);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM habit_sessions WHERE habit_id = ?", Integer.class, habitId)).isEqualTo(1);
    }

    @Test
    void concurrentPausesCountTimeOnce() throws Exception {
        long id = start();
        advance(60);
        assertThat(inParallel(6, () -> act(id, "pause")))
                .containsOnlyOnce(200).filteredOn(code -> code != 200).hasSize(5).containsOnly(400);
        assertThat(accumulated(id)).isEqualTo(60);
    }

    // ---------------------------------------------------------------- Quá hạn (TC-06)

    @Test
    void finishIsAllowedUpToExpiryThenRejected() throws Exception {
        long onTime = start();
        advance(FOUR_HOURS);
        act(onTime, "finish").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.session.accumulatedSec").value(FOUR_HOURS));

        long late = start();
        advance(FOUR_HOURS + 1);
        for (String action : List.of("pause", "resume", "finish")) {
            expectError(act(late, action), 409, "SESSION_EXPIRED");
        }
        active(owner).andExpect(status().isNoContent());
        assertThat(accumulated(late)).isZero();

        expiryJob.expireOverdueSessions();
        expectError(act(late, "finish"), 409, "SESSION_EXPIRED");
    }

    @Test
    void jobExpiresOnlyOverdueSessionsAndKeepsConfirmedTime() throws Exception {
        long overdue = start();
        advance(60);
        act(overdue, "pause");
        advance(10);
        act(overdue, "resume");
        advance(FOUR_HOURS - 70);
        long otherHabit = insertHabit(ownerId);
        long recent = idOf(startSession(otherHabit));

        expiryJob.expireOverdueSessions();
        assertThat(statusOf(overdue)).as("đúng lúc expiresAt thì chưa quá hạn").isEqualTo("RUNNING");

        advance(1);
        expiryJob.expireOverdueSessions();
        assertThat(statusOf(overdue)).isEqualTo("EXPIRED");
        assertThat(accumulated(overdue)).isEqualTo(60);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT ended_at = expires_at FROM habit_sessions WHERE id = ?", Boolean.class, overdue)).isTrue();
        assertThat(statusOf(recent)).isEqualTo("RUNNING");
        startSession(habitId).andExpect(status().isCreated());
    }

    @Test
    void forgottenSessionDoesNotBlockNewStartBeforeJobRuns() throws Exception {
        long forgotten = start();
        advance(FOUR_HOURS + 1);
        long fresh = idOf(startSession(habitId).andExpect(status().isCreated()));
        assertThat(statusOf(forgotten)).isEqualTo("EXPIRED");
        assertThat(statusOf(fresh)).isEqualTo("RUNNING");
    }

    // ---------------------------------------------------------------- Huỷ và liên kết với thói quen

    @Test
    void cancelDoesNotCountRunningTimeAndAllowsNewSession() throws Exception {
        long id = start();
        advance(45);
        act(id, "cancel").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.elapsedSec").value(0))
                .andExpect(jsonPath("$.data.endedAt").value("2026-12-28T02:00:45Z"));
        startSession(habitId).andExpect(status().isCreated());
    }

    @Test
    void pausingOrArchivingHabitCancelsOpenSession() throws Exception {
        long running = start();
        changeHabitStatus("PAUSED").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.activeSessionId").value(nullValue()));
        assertThat(statusOf(running)).isEqualTo("CANCELLED");
        expectError(startSession(habitId), 409, "HABIT_NOT_ACTIVE");

        changeHabitStatus("ACTIVE").andExpect(status().isOk());
        long paused = start();
        act(paused, "pause");
        changeHabitStatus("ARCHIVED").andExpect(status().isOk());
        assertThat(statusOf(paused)).isEqualTo("CANCELLED");
        expectError(startSession(habitId), 409, "HABIT_NOT_ACTIVE");
    }

    @Test
    void habitShowsActiveSessionId() throws Exception {
        expectActiveSessionId(null);
        long id = start();
        expectActiveSessionId((int) id);
        act(id, "pause");
        expectActiveSessionId((int) id);
        advance(FOUR_HOURS + 1);
        expectActiveSessionId(null);
    }

    // ---------------------------------------------------------------- Request sai

    @Test
    void invalidTransitionsReturn400() throws Exception {
        long id = start();
        expectError(act(id, "resume"), 400, "INVALID_STATE_TRANSITION");
        act(id, "pause");
        expectError(act(id, "pause"), 400, "INVALID_STATE_TRANSITION");
        act(id, "finish").andExpect(status().isOk());
        for (String action : List.of("pause", "resume", "finish", "cancel")) {
            expectError(act(id, action), 400, "INVALID_STATE_TRANSITION");
        }
    }

    @Test
    void otherUsersCannotSeeOrControlSession() throws Exception {
        long id = start();
        for (String token : List.of(TestJwt.memberOf(NEXT_USER_ID.incrementAndGet(), "Asia/Ho_Chi_Minh"),
                TestJwt.adminOf(NEXT_USER_ID.incrementAndGet()))) {
            expectError(send(token, post(HABITS + habitId + "/sessions/start")), 403, "NOT_RESOURCE_OWNER");
            expectError(active(token), 403, "NOT_RESOURCE_OWNER");
            for (String action : List.of("pause", "resume", "finish", "cancel")) {
                expectError(send(token, post(SESSIONS + id + "/" + action)), 403, "NOT_RESOURCE_OWNER");
            }
        }
        assertThat(statusOf(id)).isEqualTo("RUNNING");
        mockMvc.perform(post(SESSIONS + id + "/pause")).andExpect(status().isUnauthorized());
    }

    @Test
    void unknownIdsReturn404AndMalformedIdsReturn400() throws Exception {
        expectError(startSession(999_999), 404, "RESOURCE_NOT_FOUND");
        expectError(send(owner, get(HABITS + "999999/sessions/active")), 404, "RESOURCE_NOT_FOUND");
        for (String action : List.of("pause", "resume", "finish", "cancel")) {
            expectError(act(999_999, action), 404, "RESOURCE_NOT_FOUND");
        }
        expectError(send(owner, post(SESSIONS + "abc/pause")), 400, "VALIDATION_ERROR");
    }

    @Test
    void invalidFinishBodyDoesNotCloseSession() throws Exception {
        long id = start();
        expectError(finishWithBody(id, "{\"autoCheckIn\": \"có\"}"), 400, "VALIDATION_ERROR");
        expectError(finishWithBody(id, "{\"autoCheckIn\": true, \"achievedValue\": 0}"), 400, "VALIDATION_ERROR");
        assertThat(statusOf(id)).isEqualTo("RUNNING");
        finishWithBody(id, "{\"autoCheckIn\": false}").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.checkIn").value(nullValue()))
                .andExpect(jsonPath("$.data.checkInSkippedReason").value(nullValue()));
    }

    // ---------------------------------------------------------------- Hỗ trợ

    private interface Call {
        ResultActions run() throws Exception;
    }

    /** Gửi cùng lúc n request, trả về các mã HTTP. */
    private static List<Integer> inParallel(int n, Call call) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(n);
        try {
            CountDownLatch go = new CountDownLatch(1);
            List<Future<Integer>> futures = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                futures.add(pool.submit(() -> {
                    go.await();
                    return call.run().andReturn().getResponse().getStatus();
                }));
            }
            go.countDown();
            List<Integer> codes = new ArrayList<>();
            for (Future<Integer> future : futures) {
                codes.add(future.get());
            }
            return codes;
        } finally {
            pool.shutdownNow();
        }
    }

    private void setNow(Instant instant) {
        now = instant;
        when(clock.instant()).thenReturn(instant);
    }

    private void advance(long seconds) {
        setNow(now.plusSeconds(seconds));
    }

    private long insertHabit(long userId) {
        String title = java.util.UUID.randomUUID().toString();
        jdbcTemplate.update("INSERT INTO habits (user_id, category_id, title, unit, target_value) "
                + "VALUES (?, 1, ?, 'phút', 30)", userId, title);
        Long id = jdbcTemplate.queryForObject("SELECT id FROM habits WHERE title = ?", Long.class, title);
        jdbcTemplate.update("INSERT INTO habit_schedules (habit_id, start_date) VALUES (?, '2026-12-01')", id);
        return id;
    }

    private long start() throws Exception {
        return idOf(startSession(habitId).andExpect(status().isCreated()));
    }

    private ResultActions startSession(long habit) throws Exception {
        return send(owner, post(HABITS + habit + "/sessions/start"));
    }

    private ResultActions active(String token) throws Exception {
        return send(token, get(HABITS + habitId + "/sessions/active"));
    }

    private ResultActions act(long sessionId, String action) throws Exception {
        return send(owner, post(SESSIONS + sessionId + "/" + action));
    }

    private ResultActions finishWithBody(long sessionId, String json) throws Exception {
        return send(owner, post(SESSIONS + sessionId + "/finish")
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions changeHabitStatus(String status) throws Exception {
        return send(owner, patch(HABITS + habitId + "/status")
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"" + status + "\"}"));
    }

    private ResultActions send(String token, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.header("Authorization", "Bearer " + token));
    }

    private void expectActiveSessionId(Integer expected) throws Exception {
        send(owner, get(HABITS + habitId)).andExpect(jsonPath("$.data.activeSessionId").value(expected));
        send(owner, get("/api/v1/habits")).andExpect(jsonPath("$.data[0].activeSessionId").value(expected));
    }

    private static void expectConflict(ResultActions result, long activeSessionId) throws Exception {
        expectError(result, 409, "SESSION_CONFLICT");
        result.andExpect(jsonPath("$.error.details[0].field").value("activeSessionId"))
                .andExpect(jsonPath("$.error.details[0].message").value(String.valueOf(activeSessionId)));
    }

    private static void expectError(ResultActions result, int httpStatus, String code) throws Exception {
        result.andExpect(status().is(httpStatus)).andExpect(jsonPath("$.error.code").value(code));
    }

    private String statusOf(long sessionId) {
        return jdbcTemplate.queryForObject("SELECT status FROM habit_sessions WHERE id = ?", String.class, sessionId);
    }

    private int accumulated(long sessionId) {
        return jdbcTemplate.queryForObject(
                "SELECT accumulated_sec FROM habit_sessions WHERE id = ?", Integer.class, sessionId);
    }

    private long idOf(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).at("/data/id").asLong();
    }
}
