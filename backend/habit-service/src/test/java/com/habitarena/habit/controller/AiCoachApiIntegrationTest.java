package com.habitarena.habit.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitarena.habit.MySqlContainerConfig;
import com.habitarena.habit.support.FakeAiProvider;
import com.habitarena.habit.support.TestJwt;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * T064–T066 (TC-14): API AI Coach trên MySQL thật với nhà cung cấp AI giả. Thói quen chỉ đổi sau khi chủ của nó xác
 * nhận; mọi câu trả lời hỏng của AI đều bị chặn và không để lại đề xuất. Không có Docker thì tự bỏ qua.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(MySqlContainerConfig.class)
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("it")
class AiCoachApiIntegrationTest {

    private static final String COACH = "/api/v1/ai-coach";
    private static final String RECOMMENDATIONS = COACH + "/recommendations";
    private static final String VIETNAM = "Asia/Ho_Chi_Minh";
    private static final int EVERY_DAY = 127;
    private static final AtomicLong NEXT_USER_ID = new AtomicLong(90_000);
    private static final FakeAiProvider PROVIDER = new FakeAiProvider();

    @DynamicPropertySource
    static void aiProperties(DynamicPropertyRegistry registry) {
        registry.add("habitarena.ai.base-url", PROVIDER::baseUrl);
        registry.add("habitarena.ai.api-key", () -> "test-key");
        registry.add("habitarena.ai.model", () -> "fake-model");
        registry.add("habitarena.ai.timeout", () -> "2s");
    }

    @MockitoBean
    private Clock clock;
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private long ownerId;
    private String owner;
    private long habitId;

    @AfterAll
    static void stopProvider() {
        PROVIDER.close();
    }

    @BeforeEach
    void setUp() {
        // Thứ Hai 28/12/2026, 09:00 giờ Việt Nam. Bảy ngày gần nhất: thứ Ba 22 → thứ Hai 28
        setNow("2026-12-28T02:00:00.700Z");
        ownerId = NEXT_USER_ID.incrementAndGet();
        owner = TestJwt.memberOf(ownerId, VIETNAM);
        habitId = insertHabit(EVERY_DAY);
        PROVIDER.clearRequests();
        PROVIDER.replyContent(suggestion(25, 6));
    }

    // ---------------------------------------------------------------- Phân tích

    @Test
    void analysisStoresPendingRecommendationAndLeavesHabitUnchanged() throws Exception {
        insertCheckIns(30, "2026-12-22", "2026-12-23", "2026-12-24", "2026-12-25", "2026-12-27");
        insertSession("COMPLETED", 20 * 60);
        insertSession("COMPLETED", 25 * 60);
        insertSession("CANCELLED", 90 * 60);
        analyze().andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.habitId").value(habitId))
                .andExpect(jsonPath("$.data.status").value("PENDING_CONFIRMATION"))
                .andExpect(jsonPath("$.data.currentTarget").value(30))
                .andExpect(jsonPath("$.data.suggestedTarget").value(25))
                .andExpect(jsonPath("$.data.suggestedDaysPerWeek").value(6))
                // Bỏ thứ Bảy vì là ngày vừa bị lỡ
                .andExpect(jsonPath("$.data.suggestedDays", contains("MON", "TUE", "WED", "THU", "FRI", "SUN")))
                .andExpect(jsonPath("$.data.createdAt").value("2026-12-28T02:00:00Z"))
                .andExpect(jsonPath("$.data.confirmedAt").value(nullValue()));
        assertHabit(30, EVERY_DAY);

        String sent = PROVIDER.requests().getFirst().userMessage();
        JsonNode stats = objectMapper.readTree(sent.substring(sent.indexOf('{')));
        // Hôm nay chưa check-in nên không tính là ngày bỏ lỡ
        assertThat(stats).isEqualTo(objectMapper.readTree("""
                {"unit": "phút", "currentTarget": 30, "currentDaysPerWeek": 7, "dueDays": 6, "completedDays": 5,
                 "averageAchievedValue": 30.0, "averageSessionMinutes": 22.5, "currentStreak": 1,
                 "minTarget": 15, "maxTarget": 45}"""));
        assertThat(PROVIDER.requests().getFirst().body().toString())
                .doesNotContain("Tên riêng tư", "chien@habitarena.vn", String.valueOf(ownerId));
    }

    @Test
    void tooLittleHistoryIsRejectedBeforeCallingAi() throws Exception {
        // Chỉ thứ Hai và thứ Ba: 2 ngày đến lịch trong 7 ngày
        habitId = insertHabit(3);
        expectError(analyze(), 400, "INSUFFICIENT_HISTORY");
        assertThat(PROVIDER.requests()).isEmpty();
        assertThat(usage()).isZero();
    }

    @Test
    void invalidAiAnswersAreNotStored() throws Exception {
        for (String answer : List.of("không phải JSON", "{}",
                "{\"suggestedTarget\": 25, \"suggestedDaysPerWeek\": 6, \"rationale\": \"thiếu nhận xét\"}",
                suggestion(-5, 6), suggestion(46, 6))) {
            resetUsage();
            PROVIDER.replyContent(answer);
            expectError(analyze(), 422, "AI_RESPONSE_INVALID");
            assertThat(usage()).as("trả lời sai vẫn tốn phí nên vẫn tính lượt").isEqualTo(1);
        }
        assertThat(countRecommendations()).isZero();
        assertHabit(30, EVERY_DAY);
    }

    @Test
    void unavailableAiLeavesOtherFeaturesWorkingAndKeepsQuota() throws Exception {
        PROVIDER.replyRaw(429, "{\"error\": {\"message\": \"quota\"}}");
        expectError(analyze(), 503, "AI_PROVIDER_UNAVAILABLE");
        PROVIDER.replyAfter(4000, suggestion(25, 6));
        expectError(analyze(), 503, "AI_PROVIDER_UNAVAILABLE");
        assertThat(usage()).isZero();
        assertThat(countRecommendations()).isZero();
        send(post("/api/v1/habits/" + habitId + "/check-ins")).andExpect(status().isCreated());
    }

    @Test
    void dailyLimitHoldsUnderConcurrencyAndResetsNextLocalDay() throws Exception {
        List<Callable<MvcResult>> calls = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            calls.add(() -> analyze().andReturn());
        }
        List<Integer> statuses = new ArrayList<>();
        for (MvcResult result : inParallel(calls)) {
            statuses.add(result.getResponse().getStatus());
        }
        assertThat(statuses).filteredOn(s -> s == 201).hasSize(5);
        assertThat(statuses).filteredOn(s -> s == 429).hasSize(3);
        assertThat(PROVIDER.requests()).hasSize(5);
        expectError(analyze(), 429, "AI_DAILY_LIMIT_REACHED");
        // 00:30 thứ Ba giờ Việt Nam, vẫn là thứ Hai theo UTC
        setNow("2026-12-28T17:30:00Z");
        analyze().andExpect(status().isCreated());
    }

    // ---------------------------------------------------------------- Xác nhận, từ chối

    @Test
    void confirmingAppliesTargetAndSchedule() throws Exception {
        insertCheckIns(30, "2026-12-27");
        long id = analyzed();
        confirm(id).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recommendation.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.data.recommendation.confirmedAt").value("2026-12-28T02:00:00Z"))
                .andExpect(jsonPath("$.data.habit.targetValue").value(25))
                .andExpect(jsonPath("$.data.habit.schedule.frequencyType").value("CUSTOM"))
                .andExpect(jsonPath("$.data.habit.schedule.daysOfWeek", hasSize(6)))
                .andExpect(jsonPath("$.data.habit.schedule.startDate").value("2026-12-01"));
        // Bốn ngày bị lỡ là T3–T7, bỏ ngày cuối tuần nhất trong số đó
        assertHabit(25, EVERY_DAY - 32);
        expectError(confirm(id), 409, "RECOMMENDATION_ALREADY_RESOLVED");
        expectError(reject(id), 409, "RECOMMENDATION_ALREADY_RESOLVED");
    }

    @Test
    void rejectingKeepsHabit() throws Exception {
        long id = analyzed();
        reject(id).andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("REJECTED"))
                .andExpect(jsonPath("$.data.confirmedAt").value(nullValue()));
        assertHabit(30, EVERY_DAY);
        expectError(confirm(id), 409, "RECOMMENDATION_ALREADY_RESOLVED");
        assertHabit(30, EVERY_DAY);
    }

    @Test
    void concurrentConfirmAndRejectResolveOnce() throws Exception {
        for (int round = 0; round < 4; round++) {
            resetUsage();
            habitId = insertHabit(EVERY_DAY);
            long id = analyzed();
            List<MvcResult> results = inParallel(List.of(() -> confirm(id).andReturn(), () -> reject(id).andReturn(),
                    () -> confirm(id).andReturn()));
            assertThat(results).extracting(r -> r.getResponse().getStatus()).containsOnlyOnce(200)
                    .filteredOn(s -> s == 409).hasSize(2);
            boolean accepted = results.get(1).getResponse().getStatus() != 200;
            assertHabit(accepted ? 25 : 30, accepted ? EVERY_DAY - 64 : EVERY_DAY);
        }
    }

    @Test
    void staleRecommendationsCannotBeConfirmed() throws Exception {
        long older = analyzed();
        long newer = analyzed();
        expectError(confirm(older), 409, "RECOMMENDATION_OUTDATED");
        jdbcTemplate.update("UPDATE habits SET target_value = 100 WHERE id = ?", habitId);
        expectError(confirm(newer), 409, "RECOMMENDATION_OUTDATED");
        assertHabit(100, EVERY_DAY);
        reject(older).andExpect(status().isOk());

        jdbcTemplate.update("UPDATE habits SET target_value = 30 WHERE id = ?", habitId);
        send(patch("/api/v1/habits/" + habitId + "/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\": \"ARCHIVED\"}")).andExpect(status().isOk());
        expectError(confirm(newer), 409, "HABIT_ARCHIVED");
        expectError(analyze(), 409, "HABIT_NOT_ACTIVE");
    }

    @Test
    void addedDaysAvoidBreakingTheStreak() throws Exception {
        // T2, T4, T6; đạt mục tiêu T6 25/12, hôm nay T2 chưa check-in: T7 và CN đã trôi qua
        habitId = insertHabit(1 + 4 + 16);
        insertCheckIns(30, "2026-12-23", "2026-12-25");
        jdbcTemplate.update("UPDATE habits SET current_streak = 2, best_streak = 2 WHERE id = ?", habitId);

        PROVIDER.replyContent(suggestion(30, 5));
        long safe = id(analyze().andExpect(jsonPath("$.data.suggestedDays",
                contains("MON", "TUE", "WED", "THU", "FRI"))));
        confirm(safe).andExpect(status().isOk()).andExpect(jsonPath("$.data.habit.currentStreak").value(2));

        PROVIDER.replyContent(suggestion(30, 7));
        long breaking = id(analyze());
        expectError(confirm(breaking), 409, "STREAK_WOULD_BREAK");
        assertHabit(30, 31);
        send(post("/api/v1/habits/" + habitId + "/check-ins")).andExpect(status().isCreated());
        confirm(breaking).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.habit.currentStreak").value(3))
                .andExpect(jsonPath("$.data.habit.schedule.frequencyType").value("DAILY"));
    }

    // ---------------------------------------------------------------- Lịch sử và quyền

    @Test
    void historyIsFilteredAndNewestFirst() throws Exception {
        long first = analyzed();
        reject(first);
        long second = analyzed();
        long firstHabit = habitId;
        habitId = insertHabit(EVERY_DAY);
        long third = analyzed();

        send(get(RECOMMENDATIONS)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].id", contains((int) third, (int) second, (int) first)))
                .andExpect(jsonPath("$.meta.totalElements").value(3));
        send(get(RECOMMENDATIONS + "?habitId=" + firstHabit)).andExpect(jsonPath("$.data", hasSize(2)));
        send(get(RECOMMENDATIONS + "?status=REJECTED")).andExpect(jsonPath("$.data[*].id", contains((int) first)));
        send(get(RECOMMENDATIONS + "?size=2&page=1")).andExpect(jsonPath("$.data", hasSize(1)));
        expectError(send(get(RECOMMENDATIONS + "?status=abc")), 400, "VALIDATION_ERROR");
        expectError(send(get(RECOMMENDATIONS + "?size=101")), 400, "VALIDATION_ERROR");
    }

    @Test
    void otherUsersCannotSeeOrResolve() throws Exception {
        long id = analyzed();
        PROVIDER.clearRequests();
        owner = TestJwt.memberOf(NEXT_USER_ID.incrementAndGet(), VIETNAM);
        expectError(analyze(), 403, "NOT_RESOURCE_OWNER");
        expectError(confirm(id), 403, "NOT_RESOURCE_OWNER");
        expectError(reject(id), 403, "NOT_RESOURCE_OWNER");
        send(get(RECOMMENDATIONS + "?habitId=" + habitId)).andExpect(jsonPath("$.data", hasSize(0)));
        expectError(confirm(999_999), 404, "RESOURCE_NOT_FOUND");
        mockMvc.perform(post(RECOMMENDATIONS + "/" + id + "/confirm")).andExpect(status().isUnauthorized());
        assertThat(PROVIDER.requests()).isEmpty();
        assertHabit(30, EVERY_DAY);
    }

    // ---------------------------------------------------------------- Hỗ trợ

    private static String suggestion(int target, int days) {
        return "{\"summaryText\": \"Bạn làm tốt lắm.\", \"suggestedTarget\": " + target
                + ", \"suggestedDaysPerWeek\": " + days + ", \"rationale\": \"Giữ nhịp đều.\"}";
    }

    private static List<MvcResult> inParallel(List<Callable<MvcResult>> calls) throws Exception {
        try (ExecutorService pool = Executors.newFixedThreadPool(calls.size())) {
            List<MvcResult> results = new ArrayList<>();
            for (Future<MvcResult> future : pool.invokeAll(calls)) {
                results.add(future.get());
            }
            return results;
        }
    }

    private void setNow(String instant) {
        when(clock.instant()).thenReturn(Instant.parse(instant));
    }

    private long insertHabit(int daysMask) {
        String title = "Tên riêng tư " + UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO habits (user_id, category_id, title, unit, target_value) "
                + "VALUES (?, 1, ?, 'phút', 30)", ownerId, title);
        Long id = jdbcTemplate.queryForObject("SELECT id FROM habits WHERE title = ?", Long.class, title);
        jdbcTemplate.update("INSERT INTO habit_schedules (habit_id, frequency_type, days_of_week_mask, start_date) "
                + "VALUES (?, 'CUSTOM', ?, '2026-12-01')", id, daysMask);
        return id;
    }

    private void insertCheckIns(int value, String... dates) {
        for (String date : dates) {
            jdbcTemplate.update("INSERT INTO habit_check_ins (habit_id, user_id, local_date, achieved_value, "
                    + "is_completed, checked_in_at_utc) VALUES (?, ?, ?, ?, ?, ?)", habitId, ownerId, date, value,
                    value >= 30, date + " 02:00:00");
        }
        jdbcTemplate.update("UPDATE habits SET current_streak = 1, best_streak = 1 WHERE id = ?", habitId);
    }

    private void insertSession(String status, int seconds) {
        jdbcTemplate.update("INSERT INTO habit_sessions (habit_id, user_id, status, started_at, ended_at, "
                + "accumulated_sec, expires_at) VALUES (?, ?, ?, '2026-12-25 01:00:00', '2026-12-25 02:00:00', ?, "
                + "'2026-12-25 05:00:00')", habitId, ownerId, status, seconds);
    }

    private ResultActions analyze() throws Exception {
        return send(post(COACH + "/habits/" + habitId + "/analyze"));
    }

    private long analyzed() throws Exception {
        return id(analyze().andExpect(status().isCreated()));
    }

    private long id(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsByteArray()).at("/data/id").asLong();
    }

    private ResultActions confirm(long id) throws Exception {
        return send(post(RECOMMENDATIONS + "/" + id + "/confirm"));
    }

    private ResultActions reject(long id) throws Exception {
        return send(post(RECOMMENDATIONS + "/" + id + "/reject"));
    }

    private ResultActions send(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.header("Authorization", "Bearer " + owner));
    }

    private static void expectError(ResultActions result, int httpStatus, String code) throws Exception {
        result.andExpect(status().is(httpStatus)).andExpect(jsonPath("$.error.code").value(code));
    }

    private void assertHabit(int target, int daysMask) {
        Map<String, Object> row = jdbcTemplate.queryForMap("SELECT h.target_value, s.days_of_week_mask FROM habits h "
                + "JOIN habit_schedules s ON s.habit_id = h.id WHERE h.id = ?", habitId);
        assertThat(((Number) row.get("target_value")).intValue()).isEqualTo(target);
        assertThat(((Number) row.get("days_of_week_mask")).intValue()).isEqualTo(daysMask);
    }

    private int countRecommendations() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM ai_recommendations WHERE habit_id = ?",
                Integer.class, habitId);
    }

    private int usage() {
        return jdbcTemplate.queryForObject("SELECT COALESCE(SUM(request_count), 0) FROM ai_daily_usage "
                + "WHERE user_id = ?", Integer.class, ownerId);
    }

    private void resetUsage() {
        jdbcTemplate.update("DELETE FROM ai_daily_usage WHERE user_id = ?", ownerId);
    }
}
