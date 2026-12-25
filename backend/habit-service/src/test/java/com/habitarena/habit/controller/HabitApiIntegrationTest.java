package com.habitarena.habit.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitarena.habit.MySqlContainerConfig;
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
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * T027–T028: API thói quen trên MySQL thật: vòng đời, bộ lọc và quyền sở hữu giữa hai người dùng.
 * Mỗi test dùng cặp userId mới nên không phụ thuộc dữ liệu của nhau. Không có Docker thì tự bỏ qua.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(MySqlContainerConfig.class)
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("it")
class HabitApiIntegrationTest {

    private static final String HABITS = "/api/v1/habits";
    private static final String VIETNAM = "Asia/Ho_Chi_Minh";
    /** 18:30 Chủ nhật 20/12 theo UTC = 01:30 thứ Hai 21/12 ở Việt Nam. */
    private static final Instant NOW = Instant.parse("2026-12-20T18:30:00Z");
    private static final long HEALTH = 1;
    private static final long STUDY = 2;
    private static final AtomicLong NEXT_USER_ID = new AtomicLong(1000);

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
    private String other;

    @BeforeEach
    void setUp() {
        when(clock.instant()).thenReturn(NOW);
        ownerId = NEXT_USER_ID.incrementAndGet();
        owner = TestJwt.memberOf(ownerId, VIETNAM);
        other = TestJwt.memberOf(NEXT_USER_ID.incrementAndGet(), VIETNAM);
    }

    // ---------------------------------------------------------------- Danh mục

    @Test
    void listsOnlyActiveCategories() throws Exception {
        long hidden = insertCategory(false);
        send(owner, get("/api/v1/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].name").value("Sức khỏe & Thể chất"))
                .andExpect(jsonPath("$.data[0].slug").value("suc-khoe-the-chat"))
                .andExpect(jsonPath("$.data[0].active").value(true))
                .andExpect(jsonPath("$.data[?(@.id == " + hidden + ")]").isEmpty());
    }

    // ---------------------------------------------------------------- Tạo, xem, sửa

    @Test
    void createdHabitIsActiveAndReadableByOwner() throws Exception {
        // Gửi kèm userId và status giả: bị bỏ qua, chủ sở hữu luôn là người trong token
        Map<String, Object> body = new java.util.HashMap<>(habit("  Đọc sách  ", STUDY, "WED", "MON"));
        body.put("userId", 999);
        body.put("status", "ARCHIVED");
        long id = idOf(send(owner, post(HABITS), body).andExpect(status().isCreated()));

        send(owner, get(HABITS + "/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Đọc sách"))
                .andExpect(jsonPath("$.data.category.id").value(STUDY))
                .andExpect(jsonPath("$.data.unit").value("phút"))
                .andExpect(jsonPath("$.data.targetValue").value(30))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.currentStreak").value(0))
                .andExpect(jsonPath("$.data.bestStreak").value(0))
                .andExpect(jsonPath("$.data.schedule.frequencyType").value("CUSTOM"))
                .andExpect(jsonPath("$.data.schedule.daysOfWeek", contains("MON", "WED")))
                .andExpect(jsonPath("$.data.schedule.startDate").value("2026-12-01"))
                .andExpect(jsonPath("$.data.dueToday").value(true))
                .andExpect(jsonPath("$.data.createdAt").isNotEmpty());
        assertThat(jdbcTemplate.queryForObject("SELECT user_id FROM habits WHERE id = ?", Long.class, id))
                .isEqualTo(ownerId);
    }

    @Test
    void unknownOrHiddenCategoryIsNotAvailable() throws Exception {
        for (long categoryId : new long[]{999_999, insertCategory(false)}) {
            expectError(send(owner, post(HABITS), habit("Chạy bộ", categoryId, "MON")),
                    400, "CATEGORY_NOT_AVAILABLE");
        }
        send(owner, get(HABITS)).andExpect(jsonPath("$.data", empty()));
    }

    @Test
    void updateReplacesFieldsAndKeepsSingleSchedule() throws Exception {
        long id = create(owner, "Đọc sách", STUDY, "MON");

        send(owner, put(HABITS + "/" + id), habit("Chạy bộ", HEALTH, "SAT", "SUN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(id))
                .andExpect(jsonPath("$.data.title").value("Chạy bộ"))
                .andExpect(jsonPath("$.data.category.id").value(HEALTH))
                .andExpect(jsonPath("$.data.schedule.daysOfWeek", contains("SAT", "SUN")))
                .andExpect(jsonPath("$.data.dueToday").value(false));
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM habit_schedules WHERE habit_id = ?", Integer.class, id)).isEqualTo(1);
    }

    @Test
    void habitKeepsItsCategoryAfterCategoryIsHidden() throws Exception {
        long category = insertCategory(true);
        long id = create(owner, "Vẽ", category, "MON");
        jdbcTemplate.update("UPDATE categories SET is_active = FALSE WHERE id = ?", category);

        send(owner, put(HABITS + "/" + id), habit("Vẽ tranh", category, "MON"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Vẽ tranh"));
    }

    // ---------------------------------------------------------------- Trạng thái

    @Test
    void pauseResumeThenArchiveIsFinal() throws Exception {
        long id = create(owner, "Thiền", HEALTH, "MON");

        changeStatus(owner, id, "PAUSED").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAUSED"))
                .andExpect(jsonPath("$.data.dueToday").value(false));
        expectError(changeStatus(owner, id, "PAUSED"), 400, "INVALID_STATE_TRANSITION");
        changeStatus(owner, id, "ACTIVE").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.dueToday").value(true));
        expectError(changeStatus(owner, id, "ACTIVE"), 400, "INVALID_STATE_TRANSITION");
        changeStatus(owner, id, "ARCHIVED").andExpect(status().isOk());

        for (String next : List.of("ACTIVE", "PAUSED", "ARCHIVED")) {
            expectError(changeStatus(owner, id, next), 400, "INVALID_STATE_TRANSITION");
        }
        expectError(send(owner, put(HABITS + "/" + id), habit("Đổi tên", HEALTH, "MON")), 409, "HABIT_ARCHIVED");
        // Vẫn xem lại được
        send(owner, get(HABITS + "/" + id)).andExpect(jsonPath("$.data.status").value("ARCHIVED"))
                .andExpect(jsonPath("$.data.title").value("Thiền"));
    }

    // ---------------------------------------------------------------- Bộ lọc

    @Test
    void filtersByStatusAndCategory() throws Exception {
        int active = (int) create(owner, "Active", HEALTH, "MON");
        int paused = (int) create(owner, "Paused", STUDY, "MON");
        int archived = (int) create(owner, "Archived", STUDY, "MON");
        changeStatus(owner, paused, "PAUSED").andExpect(status().isOk());
        changeStatus(owner, archived, "ARCHIVED").andExpect(status().isOk());

        // Mặc định ẩn ARCHIVED, mới nhất trước
        expectIds("", paused, active);
        expectIds("?status=ARCHIVED", archived);
        expectIds("?status=ACTIVE&status=ARCHIVED", archived, active);
        expectIds("?categoryId=" + STUDY, paused);
        expectIds("?categoryId=" + STUDY + "&status=PAUSED&status=ARCHIVED", archived, paused);
        expectIds("?categoryId=999999");
        // Thói quen PAUSED không bao giờ là việc của hôm nay
        expectIds("?todayOnly=true", active);
        expectIds("?todayOnly=true&status=PAUSED");
    }

    @Test
    void invalidFilterReturns400() throws Exception {
        expectError(send(owner, get(HABITS + "?status=DELETED")), 400, "VALIDATION_ERROR");
        expectError(send(owner, get(HABITS + "?categoryId=abc")), 400, "VALIDATION_ERROR");
        expectError(send(owner, get(HABITS + "?todayOnly=maybe")), 400, "VALIDATION_ERROR");
    }

    @Test
    void todayOnlyUsesTimezoneFromToken() throws Exception {
        int monday = (int) create(owner, "Thứ Hai", HEALTH, "MON");
        int sunday = (int) create(owner, "Chủ nhật", HEALTH, "SUN");

        // Cùng một thời điểm: ở Việt Nam đã sang thứ Hai, ở London vẫn là Chủ nhật
        expectIds("?todayOnly=true", monday);
        send(TestJwt.memberOf(ownerId, "Europe/London"), get(HABITS + "?todayOnly=true"))
                .andExpect(jsonPath("$.data[*].id", contains(sunday)));
    }

    @Test
    void todayOnlyRespectsStartAndEndDate() throws Exception {
        createWithDates("Đã kết thúc", "2026-12-01", "2026-12-20");
        createWithDates("Chưa bắt đầu", "2026-12-22", null);
        int lastDay = (int) createWithDates("Ngày cuối", "2026-12-01", "2026-12-21");
        expectIds("?todayOnly=true", lastDay);
    }

    // ---------------------------------------------------------------- Phân quyền

    @Test
    void otherMemberAndAdminCannotReadOrChangeHabit() throws Exception {
        long id = create(owner, "Riêng tư", HEALTH, "MON");

        // SYSTEM_ADMIN cũng không được đụng vào thói quen cá nhân qua API thành viên
        for (String token : List.of(other, TestJwt.adminOf(NEXT_USER_ID.incrementAndGet()))) {
            expectError(send(token, get(HABITS + "/" + id)), 403, "NOT_RESOURCE_OWNER");
            expectError(send(token, put(HABITS + "/" + id), habit("Bị sửa", HEALTH, "MON")),
                    403, "NOT_RESOURCE_OWNER");
            expectError(changeStatus(token, id, "ARCHIVED"), 403, "NOT_RESOURCE_OWNER");
            send(token, get(HABITS)).andExpect(status().isOk()).andExpect(jsonPath("$.data", empty()));
        }

        send(owner, get(HABITS + "/" + id))
                .andExpect(jsonPath("$.data.title").value("Riêng tư"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
    }

    @Test
    void unknownHabitReturns404() throws Exception {
        expectError(send(owner, get(HABITS + "/999999")), 404, "RESOURCE_NOT_FOUND");
        expectError(send(owner, put(HABITS + "/999999"), habit("X", HEALTH, "MON")), 404, "RESOURCE_NOT_FOUND");
        expectError(changeStatus(owner, 999_999, "PAUSED"), 404, "RESOURCE_NOT_FOUND");
    }

    @Test
    void anonymousAndExpiredTokensAreRejected() throws Exception {
        long id = create(owner, "Riêng tư", HEALTH, "MON");
        mockMvc.perform(get(HABITS)).andExpect(status().isUnauthorized());
        mockMvc.perform(get(HABITS + "/" + id)).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/categories")).andExpect(status().isUnauthorized());
        expectError(send(TestJwt.expired(), get(HABITS)), 401, "TOKEN_EXPIRED");
    }

    // ---------------------------------------------------------------- Hỗ trợ

    private void expectIds(String query, Integer... ids) throws Exception {
        ResultActions result = send(owner, get(HABITS + query)).andExpect(status().isOk());
        if (ids.length == 0) {
            result.andExpect(jsonPath("$.data", empty()));
        } else {
            result.andExpect(jsonPath("$.data[*].id", contains(ids)));
        }
    }

    private long create(String token, String title, long categoryId, String... days) throws Exception {
        return idOf(send(token, post(HABITS), habit(title, categoryId, days)).andExpect(status().isCreated()));
    }

    private long createWithDates(String title, String start, String end) throws Exception {
        Map<String, Object> schedule = new java.util.HashMap<>(
                Map.of("frequencyType", "WEEKLY", "daysOfWeek", List.of("MON"), "startDate", start));
        schedule.put("endDate", end);
        return idOf(send(owner, post(HABITS), Map.of("title", title, "categoryId", HEALTH, "unit", "lần",
                "targetValue", 1, "schedule", schedule)).andExpect(status().isCreated()));
    }

    private static Map<String, Object> habit(String title, long categoryId, String... days) {
        return Map.of("title", title, "categoryId", categoryId, "unit", "phút", "targetValue", 30,
                "schedule", Map.of("frequencyType", "CUSTOM", "daysOfWeek", List.of(days),
                        "startDate", "2026-12-01"));
    }

    private long insertCategory(boolean active) {
        String slug = "test-" + java.util.UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO categories (name, slug, is_active) VALUES (?, ?, ?)", slug, slug, active);
        return jdbcTemplate.queryForObject("SELECT id FROM categories WHERE slug = ?", Long.class, slug);
    }

    private ResultActions changeStatus(String token, long id, String newStatus) throws Exception {
        return send(token, patch(HABITS + "/" + id + "/status"), Map.of("status", newStatus));
    }

    private ResultActions send(String token, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.header("Authorization", "Bearer " + token));
    }

    private ResultActions send(String token, MockHttpServletRequestBuilder request, Map<String, ?> body)
            throws Exception {
        return send(token, request.contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }

    private static void expectError(ResultActions result, int httpStatus, String code) throws Exception {
        result.andExpect(status().is(httpStatus)).andExpect(jsonPath("$.error.code").value(code));
    }

    private long idOf(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString()).at("/data/id").asLong();
    }
}
