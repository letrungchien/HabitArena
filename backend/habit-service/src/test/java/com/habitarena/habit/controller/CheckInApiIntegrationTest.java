package com.habitarena.habit.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitarena.habit.MySqlContainerConfig;
import com.habitarena.habit.repository.OutboxEventRepository;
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
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * T039, T041, T042 (TC-07, TC-08): API check-in trên MySQL thật với đồng hồ giả, gồm request lặp và đồng thời,
 * mốc nửa đêm, chuỗi, tỷ lệ hoàn thành và lịch sử. Không có Docker thì tự bỏ qua.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(MySqlContainerConfig.class)
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("it")
class CheckInApiIntegrationTest {

    private static final String HABITS = "/api/v1/habits/";
    private static final String VIETNAM = "Asia/Ho_Chi_Minh";
    private static final int EVERY_DAY = 127;
    private static final AtomicLong NEXT_USER_ID = new AtomicLong(70_000);

    @MockitoBean
    private Clock clock;
    @MockitoSpyBean
    private OutboxEventRepository outboxRepository;
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private long ownerId;
    private String owner;
    private long habitId;

    @BeforeEach
    void setUp() {
        // Thứ Hai 28/12/2026, 09:00 giờ Việt Nam
        setNow("2026-12-28T02:00:00.700Z");
        ownerId = NEXT_USER_ID.incrementAndGet();
        owner = TestJwt.memberOf(ownerId, VIETNAM);
        habitId = insertHabit(EVERY_DAY, "2026-12-01");
    }

    // ---------------------------------------------------------------- Check-in một chạm

    @Test
    void oneTapCheckInUsesTargetValue() throws Exception {
        checkIn().andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.habitId").value(habitId))
                .andExpect(jsonPath("$.data.sessionId").value(nullValue()))
                .andExpect(jsonPath("$.data.localDate").value("2026-12-28"))
                .andExpect(jsonPath("$.data.achievedValue").value(30))
                .andExpect(jsonPath("$.data.completed").value(true))
                .andExpect(jsonPath("$.data.checkedInAtUtc").value("2026-12-28T02:00:00Z"))
                .andExpect(jsonPath("$.data.currentStreak").value(1))
                .andExpect(jsonPath("$.data.bestStreak").value(1))
                .andExpect(jsonPath("$.data.completionRate7d").value(0.14));
        send(get(HABITS + habitId)).andExpect(jsonPath("$.data.checkedInToday").value(true))
                .andExpect(jsonPath("$.data.currentStreak").value(1));
        send(get("/api/v1/habits")).andExpect(jsonPath("$.data[0].checkedInToday").value(true))
                .andExpect(jsonPath("$.data[0].currentStreak").value(1));
    }

    @Test
    void valueBelowTargetIsRecordedButDoesNotExtendStreak() throws Exception {
        checkIn();
        setNow("2026-12-29T02:00:00Z");
        checkIn("{\"achievedValue\": 29, \"note\": \"  Hơi mệt  \"}").andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.completed").value(false))
                .andExpect(jsonPath("$.data.note").value("Hơi mệt"))
                .andExpect(jsonPath("$.data.currentStreak").value(1));
        setNow("2026-12-30T02:00:00Z");
        expectStreak(0);
        checkIn().andExpect(jsonPath("$.data.currentStreak").value(1));
    }

    // ---------------------------------------------------------------- Event trong outbox (T047)

    @Test
    void checkInWritesMatchingOutboxEvent() throws Exception {
        MvcResult result = mockMvc.perform(post(HABITS + habitId + "/check-ins")
                .header("Authorization", "Bearer " + owner).header("X-Correlation-Id", "trace-12345678"))
                .andExpect(status().isCreated()).andReturn();
        JsonNode data = json(result).get("data");
        String eventId = data.get("eventId").asText();
        String title = jdbcTemplate.queryForObject("SELECT title FROM habits WHERE id = ?", String.class, habitId);

        var row = jdbcTemplate.queryForMap("SELECT * FROM outbox_events WHERE event_id = ?", eventId);
        assertThat(row).containsEntry("aggregate_type", "HABIT_CHECK_IN")
                .containsEntry("aggregate_id", data.get("id").asLong())
                .containsEntry("event_type", "CheckInCompleted")
                .containsEntry("status", "NEW")
                .containsEntry("correlation_id", "trace-12345678");
        assertThat(objectMapper.readTree(row.get("payload_json").toString())).isEqualTo(objectMapper.readTree("""
                {"eventId": "%s", "eventType": "CheckInCompleted", "payloadVersion": "v1",
                 "occurredAtUtc": "2026-12-28T02:00:00Z",
                 "payload": {"checkInId": %d, "habitId": %d, "habitTitle": "%s", "userId": %d, "displayName": null,
                             "localDate": "2026-12-28", "achievedValue": 30, "completed": true, "currentStreak": 1,
                             "baseXp": 20, "streakBonusXp": 1}}
                """.formatted(eventId, data.get("id").asLong(), habitId, title, ownerId)));
    }

    @Test
    void failedOutboxWriteRollsBackCheckIn() throws Exception {
        doThrow(new IllegalStateException("outbox down")).when(outboxRepository).save(any());
        checkIn().andExpect(status().isInternalServerError());
        assertThat(countCheckIns()).isZero();
        assertThat(storedStreak()).isZero();
    }

    // ---------------------------------------------------------------- Lặp và đồng thời (TC-08)

    @Test
    void repeatedCheckInOnSameDayConflicts() throws Exception {
        checkIn().andExpect(status().isCreated());
        for (int i = 0; i < 3; i++) {
            expectError(checkIn("{\"achievedValue\": 99}"), 409, "CHECKIN_ALREADY_EXISTS");
        }
        assertThat(countCheckIns()).isEqualTo(1);
        assertThat(countEvents()).isEqualTo(1);
        assertThat(storedStreak()).isEqualTo(1);
    }

    @Test
    void concurrentCheckInsCreateExactlyOne() throws Exception {
        // Lặp vài ngày để bắt được nhiều thứ tự xen kẽ khác nhau
        for (int day = 1; day <= 5; day++) {
            setNow("2026-12-2" + day + "T02:00:00Z");
            List<Callable<MvcResult>> calls = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                calls.add(() -> checkIn().andReturn());
            }
            assertOneCreatedRestConflict(inParallel(calls));
            assertThat(countCheckIns()).isEqualTo(day);
            assertThat(countEvents()).isEqualTo(day);
            assertThat(storedStreak()).isEqualTo(day);
        }
    }

    @Test
    void concurrentCheckInsOnDifferentHabitsAllSucceed() throws Exception {
        List<Callable<MvcResult>> calls = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            long other = insertHabit(EVERY_DAY, "2026-12-01");
            calls.add(() -> send(post(HABITS + other + "/check-ins")).andReturn());
        }
        for (MvcResult result : inParallel(calls)) {
            assertThat(result.getResponse().getStatus()).isEqualTo(201);
        }
    }

    @Test
    void finishingSessionWhileCheckingInKeepsOneCheckInAndCompletesSession() throws Exception {
        for (int day = 1; day <= 5; day++) {
            setNow("2026-12-2" + day + "T02:00:00Z");
            long session = startSession();
            List<MvcResult> results = inParallel(List.of(
                    () -> finish(session, "{\"autoCheckIn\": true}").andReturn(),
                    () -> checkIn().andReturn()));
            JsonNode finished = json(results.get(0));
            boolean finishCheckedIn = finished.at("/data/checkIn").isObject();
            assertThat(results.get(0).getResponse().getStatus()).isEqualTo(200);
            assertThat(finished.at("/data/session/status").asText()).isEqualTo("COMPLETED");
            assertThat(finished.at("/data/checkInSkippedReason").asText())
                    .isEqualTo(finishCheckedIn ? "null" : "CHECKIN_ALREADY_EXISTS");
            assertThat(results.get(1).getResponse().getStatus()).isEqualTo(finishCheckedIn ? 409 : 201);
            assertThat(countCheckIns()).isEqualTo(day);
            assertThat(countEvents()).isEqualTo(day);
        }
    }

    // ---------------------------------------------------------------- Ngày địa phương, chuỗi (TC-07)

    @Test
    void checkInsAroundMidnightCountAsTwoDays() throws Exception {
        setNow("2026-12-28T16:55:00Z");
        checkIn().andExpect(jsonPath("$.data.localDate").value("2026-12-28"));
        setNow("2026-12-28T17:05:00Z");
        checkIn().andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.localDate").value("2026-12-29"))
                .andExpect(jsonPath("$.data.currentStreak").value(2));
    }

    @Test
    void missedDueDayResetsStreakButKeepsBest() throws Exception {
        checkIn();
        setNow("2026-12-29T02:00:00Z");
        checkIn();
        setNow("2026-12-30T02:00:00Z");
        expectStreak(2);
        setNow("2026-12-31T02:00:00Z");
        expectStreak(0);
        checkIn().andExpect(jsonPath("$.data.currentStreak").value(1))
                .andExpect(jsonPath("$.data.bestStreak").value(2));
    }

    @Test
    void dayOffDoesNotBreakStreakAndCannotBeCheckedIn() throws Exception {
        // Thứ Hai và thứ Tư
        habitId = insertHabit(1 | 4, "2026-12-28");
        checkIn();
        setNow("2026-12-29T02:00:00Z");
        expectError(checkIn(), 400, "HABIT_NOT_DUE_TODAY");
        setNow("2026-12-30T02:00:00Z");
        checkIn().andExpect(jsonPath("$.data.currentStreak").value(2))
                .andExpect(jsonPath("$.data.completionRate7d").value(1.0));
    }

    @Test
    void movingWestFillsEarlierDayAndRecountsStreak() throws Exception {
        setNow("2026-12-27T02:00:00Z");
        checkIn();
        // 29/12 ở Việt Nam nhưng còn là 28/12 ở New York
        setNow("2026-12-28T18:00:00Z");
        checkIn().andExpect(jsonPath("$.data.localDate").value("2026-12-29"))
                .andExpect(jsonPath("$.data.currentStreak").value(1));
        owner = TestJwt.memberOf(ownerId, "America/New_York");
        checkIn().andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.localDate").value("2026-12-28"))
                .andExpect(jsonPath("$.data.currentStreak").value(3));
    }

    // ---------------------------------------------------------------- Khôi phục chuỗi

    @Test
    void brokenStreakCanBeRestoredExactlyOnce() throws Exception {
        checkIn();
        expectError(restore(), 409, "STREAK_NOT_RESTORABLE");
        setNow("2026-12-29T02:00:00Z");
        checkIn();
        setNow("2026-12-31T02:00:00Z");
        expectStreak(0);
        send(get("/api/v1/habits")).andExpect(jsonPath("$.data[0].restorableStreak").value(2));

        restore().andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentStreak").value(2))
                .andExpect(jsonPath("$.data.restorableStreak").value(0));
        expectStreak(2);
        progress("?days=7").andExpect(jsonPath("$.data.days[5].completed").value(false));
        checkIn().andExpect(jsonPath("$.data.currentStreak").value(3));

        // Đứt lần hai: hết lượt
        setNow("2027-01-02T02:00:00Z");
        expectStreak(0);
        expectError(restore(), 409, "STREAK_RESTORE_USED");
    }

    @Test
    void streakCanStillBeRestoredAfterCheckingInAgain() throws Exception {
        checkIn();
        setNow("2026-12-30T02:00:00Z");
        checkIn().andExpect(jsonPath("$.data.currentStreak").value(1));
        send(get(HABITS + habitId)).andExpect(jsonPath("$.data.restorableStreak").value(2));
        restore().andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentStreak").value(2))
                .andExpect(jsonPath("$.data.bestStreak").value(2));
        expectStreak(2);
    }

    @Test
    void concurrentRestoresSucceedOnce() throws Exception {
        checkIn();
        setNow("2026-12-30T02:00:00Z");
        checkIn();
        List<Integer> statuses = new ArrayList<>();
        for (MvcResult result : inParallel(Collections.nCopies(5, () -> restore().andReturn()))) {
            statuses.add(result.getResponse().getStatus());
        }
        assertThat(statuses).containsExactlyInAnyOrder(200, 409, 409, 409, 409);
        assertThat(storedStreak()).isEqualTo(2);
    }

    @Test
    void restoreRequiresOwnerAndActiveHabit() throws Exception {
        checkIn();
        setNow("2026-12-31T02:00:00Z");
        send(patch(HABITS + habitId + "/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\": \"PAUSED\"}")).andExpect(jsonPath("$.data.restorableStreak").value(0));
        expectError(restore(), 409, "HABIT_NOT_ACTIVE");
        owner = TestJwt.memberOf(NEXT_USER_ID.incrementAndGet(), VIETNAM);
        expectError(restore(), 403, "NOT_RESOURCE_OWNER");
    }

    // ---------------------------------------------------------------- Tự check-in khi kết thúc phiên

    @Test
    void finishWithAutoCheckInRecordsSession() throws Exception {
        long session = startSession();
        finish(session, "{\"autoCheckIn\": true, \"achievedValue\": 45, \"note\": \"Tốt\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.session.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.checkIn.sessionId").value(session))
                .andExpect(jsonPath("$.data.checkIn.achievedValue").value(45))
                .andExpect(jsonPath("$.data.checkIn.currentStreak").value(1))
                .andExpect(jsonPath("$.data.checkInSkippedReason").value(nullValue()));
    }

    @Test
    void finishStillCompletesWhenCheckInIsSkipped() throws Exception {
        checkIn();
        finish(startSession(), "{\"autoCheckIn\": true}").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.session.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.checkIn").value(nullValue()))
                .andExpect(jsonPath("$.data.checkInSkippedReason").value("CHECKIN_ALREADY_EXISTS"));

        habitId = insertHabit(2, "2026-12-01");
        finish(startSession(), "{\"autoCheckIn\": true}").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.checkInSkippedReason").value("HABIT_NOT_DUE_TODAY"));
        assertThat(countCheckIns()).isZero();
    }

    @Test
    void sessionMustBeFinishedAndBelongToHabit() throws Exception {
        long session = startSession();
        String body = "{\"sessionId\": " + session + "}";
        expectError(checkIn(body), 400, "VALIDATION_ERROR");
        finish(session, "{}");

        long ownHabit = habitId;
        habitId = insertHabit(EVERY_DAY, "2026-12-01");
        expectError(checkIn(body), 400, "VALIDATION_ERROR");
        expectError(checkIn("{\"sessionId\": 999999}"), 400, "VALIDATION_ERROR");
        habitId = ownHabit;
        checkIn(body).andExpect(status().isCreated()).andExpect(jsonPath("$.data.sessionId").value(session));
    }

    // ---------------------------------------------------------------- Lịch sử và tiến độ

    @Test
    void historyIsNewestFirstAndPaged() throws Exception {
        for (String day : List.of("25", "26", "28")) {
            setNow("2026-12-" + day + "T02:00:00Z");
            checkIn();
        }
        history("").andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(3)))
                .andExpect(jsonPath("$.data[0].localDate").value("2026-12-28"))
                .andExpect(jsonPath("$.meta.totalElements").value(3));
        history("?size=2&page=1").andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].localDate").value("2026-12-25"))
                .andExpect(jsonPath("$.meta.totalPages").value(2));
        history("?from=2026-12-26&to=2026-12-27").andExpect(jsonPath("$.data", hasSize(1)));

        history("?from=2026-01-01&to=2027-01-01").andExpect(status().isOk());
        for (String bad : List.of("?from=2026-01-01&to=2027-01-02", "?from=2026-12-28&to=2026-12-27",
                "?from=abc", "?size=101", "?page=-1")) {
            expectError(history(bad), 400, "VALIDATION_ERROR");
        }
    }

    @Test
    void progressSummarisesScheduleDays() throws Exception {
        habitId = insertHabit(EVERY_DAY, "2026-12-24");
        for (String day : List.of("24", "25", "27")) {
            setNow("2026-12-" + day + "T02:00:00Z");
            checkIn();
        }
        setNow("2026-12-28T02:00:00Z");
        // Đến lịch 5 ngày (24–28), xong 3
        progress("?days=7").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentStreak").value(1))
                .andExpect(jsonPath("$.data.bestStreak").value(2))
                .andExpect(jsonPath("$.data.completionRate7d").value(0.6))
                .andExpect(jsonPath("$.data.completionRate30d").value(0.6))
                .andExpect(jsonPath("$.data.totalAchievedValue").value(90))
                .andExpect(jsonPath("$.data.days", hasSize(7)))
                .andExpect(jsonPath("$.data.days[0].localDate").value("2026-12-22"))
                .andExpect(jsonPath("$.data.days[0].due").value(false))
                .andExpect(jsonPath("$.data.days[4].due").value(true))
                .andExpect(jsonPath("$.data.days[4].completed").value(false))
                .andExpect(jsonPath("$.data.days[5].achievedValue").value(30));
        progress("").andExpect(jsonPath("$.data.days", hasSize(30)));
        progress("?days=90").andExpect(jsonPath("$.data.days", hasSize(90)));
        expectError(progress("?days=8"), 400, "VALIDATION_ERROR");
    }

    // ---------------------------------------------------------------- Quyền và request sai

    @Test
    void invalidRequestsAreRejected() throws Exception {
        for (String body : List.of("{\"achievedValue\": 0}", "{\"achievedValue\": 1.5}",
                "{\"note\": \"" + "a".repeat(501) + "\"}")) {
            expectError(checkIn(body), 400, "VALIDATION_ERROR");
        }
        expectError(send(post(HABITS + "999999/check-ins")), 404, "RESOURCE_NOT_FOUND");
        send(patch(HABITS + habitId + "/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\": \"PAUSED\"}")).andExpect(status().isOk());
        expectError(checkIn(), 409, "HABIT_NOT_ACTIVE");
        assertThat(countCheckIns()).isZero();
    }

    @Test
    void otherUsersCannotReadOrCheckIn() throws Exception {
        long session = startSession();
        owner = TestJwt.memberOf(NEXT_USER_ID.incrementAndGet(), VIETNAM);
        expectError(checkIn(), 403, "NOT_RESOURCE_OWNER");
        expectError(history(""), 403, "NOT_RESOURCE_OWNER");
        expectError(progress(""), 403, "NOT_RESOURCE_OWNER");
        expectError(finish(session, "{\"autoCheckIn\": true}"), 403, "NOT_RESOURCE_OWNER");
        mockMvc.perform(post(HABITS + habitId + "/check-ins")).andExpect(status().isUnauthorized());
        assertThat(countCheckIns()).isZero();
    }

    // ---------------------------------------------------------------- Hỗ trợ

    private static List<MvcResult> inParallel(List<Callable<MvcResult>> calls) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(calls.size());
        try {
            CountDownLatch go = new CountDownLatch(1);
            List<Future<MvcResult>> futures = new ArrayList<>();
            for (Callable<MvcResult> call : calls) {
                futures.add(pool.submit(() -> {
                    go.await();
                    return call.call();
                }));
            }
            go.countDown();
            List<MvcResult> results = new ArrayList<>();
            for (Future<MvcResult> future : futures) {
                results.add(future.get());
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }

    private void assertOneCreatedRestConflict(List<MvcResult> results) throws Exception {
        int created = 0;
        for (MvcResult result : results) {
            if (result.getResponse().getStatus() == 201) {
                created++;
            } else {
                assertThat(result.getResponse().getStatus()).isEqualTo(409);
                assertThat(json(result).at("/error/code").asText()).isEqualTo("CHECKIN_ALREADY_EXISTS");
            }
        }
        assertThat(created).isEqualTo(1);
    }

    private void setNow(String instant) {
        when(clock.instant()).thenReturn(Instant.parse(instant));
    }

    private long insertHabit(int daysMask, String startDate) {
        String title = UUID.randomUUID().toString();
        jdbcTemplate.update("INSERT INTO habits (user_id, category_id, title, unit, target_value) "
                + "VALUES (?, 1, ?, 'phút', 30)", ownerId, title);
        Long id = jdbcTemplate.queryForObject("SELECT id FROM habits WHERE title = ?", Long.class, title);
        jdbcTemplate.update("INSERT INTO habit_schedules (habit_id, frequency_type, days_of_week_mask, start_date) "
                + "VALUES (?, 'CUSTOM', ?, ?)", id, daysMask, startDate);
        return id;
    }

    private ResultActions checkIn() throws Exception {
        return send(post(HABITS + habitId + "/check-ins"));
    }

    private ResultActions checkIn(String body) throws Exception {
        return send(post(HABITS + habitId + "/check-ins").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions restore() throws Exception {
        return send(post(HABITS + habitId + "/streak/restore"));
    }

    private ResultActions history(String query) throws Exception {
        return send(get(HABITS + habitId + "/check-ins" + query));
    }

    private ResultActions progress(String query) throws Exception {
        return send(get(HABITS + habitId + "/progress" + query));
    }

    private long startSession() throws Exception {
        return json(send(post(HABITS + habitId + "/sessions/start")).andExpect(status().isCreated()).andReturn())
                .at("/data/id").asLong();
    }

    private ResultActions finish(long sessionId, String body) throws Exception {
        return send(post("/api/v1/sessions/" + sessionId + "/finish")
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions send(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.header("Authorization", "Bearer " + owner));
    }

    private void expectStreak(int expected) throws Exception {
        send(get(HABITS + habitId)).andExpect(jsonPath("$.data.currentStreak").value(expected));
        send(get("/api/v1/habits")).andExpect(jsonPath("$.data[0].currentStreak").value(expected));
        progress("").andExpect(jsonPath("$.data.currentStreak").value(expected));
    }

    private static void expectError(ResultActions result, int httpStatus, String code) throws Exception {
        result.andExpect(status().is(httpStatus)).andExpect(jsonPath("$.error.code").value(code));
    }

    private int countCheckIns() {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM habit_check_ins WHERE habit_id = ?", Integer.class, habitId);
    }

    private int countEvents() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM outbox_events "
                + "WHERE CAST(payload_json->'$.payload.habitId' AS SIGNED) = ?", Integer.class, habitId);
    }

    private int storedStreak() {
        return jdbcTemplate.queryForObject("SELECT current_streak FROM habits WHERE id = ?", Integer.class, habitId);
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsByteArray());
    }
}
