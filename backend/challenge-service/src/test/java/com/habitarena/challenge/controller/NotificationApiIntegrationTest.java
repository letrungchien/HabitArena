package com.habitarena.challenge.controller;

import com.habitarena.challenge.MySqlContainerConfig;
import com.habitarena.challenge.RedisContainerConfig;
import com.habitarena.challenge.entity.NotificationType;
import com.habitarena.challenge.repository.NotificationRepository;
import com.habitarena.challenge.support.TestJwt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicLong;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** T058 (US-09.3): API trung tâm thông báo trên MySQL thật. Không có Docker thì tự bỏ qua. */
@SpringBootTest
@AutoConfigureMockMvc
@Import({MySqlContainerConfig.class, RedisContainerConfig.class})
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("it")
class NotificationApiIntegrationTest {

    private static final AtomicLong NEXT_USER_ID = new AtomicLong(70_000);

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private NotificationRepository repository;

    private long user;
    private long oldest;
    private long middle;
    private long newest;

    @BeforeEach
    void setUp() {
        user = NEXT_USER_ID.incrementAndGet();
        oldest = insert(user, NotificationType.STREAK_AT_RISK, 1, "2026-12-29T14:00:00Z");
        middle = insert(user, NotificationType.CHALLENGE_CHECKIN, 2, "2026-12-30T01:00:00Z");
        // Cùng một giây với cái trước: cái tạo sau vẫn đứng trên
        newest = insert(user, NotificationType.STREAK_AT_RISK, 3, "2026-12-30T01:00:00Z");
        insert(NEXT_USER_ID.incrementAndGet(), NotificationType.STREAK_AT_RISK, 1, "2026-12-30T02:00:00Z");
    }

    @Test
    void listsOwnNotificationsNewestFirst() throws Exception {
        call(get("/api/v1/notifications")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].id", contains((int) newest, (int) middle, (int) oldest)))
                .andExpect(jsonPath("$.meta.totalElements").value(3))
                .andExpect(jsonPath("$.data[2].type").value("STREAK_AT_RISK"))
                .andExpect(jsonPath("$.data[2].refId").value(1))
                .andExpect(jsonPath("$.data[2].localDate").value("2026-12-30"))
                .andExpect(jsonPath("$.data[2].read").value(false))
                .andExpect(jsonPath("$.data[2].createdAt").value("2026-12-29T14:00:00Z"))
                .andExpect(jsonPath("$.data[2].userId").doesNotExist());
        call(get("/api/v1/notifications?page=1&size=2"))
                .andExpect(jsonPath("$.data[*].id", contains((int) oldest)))
                .andExpect(jsonPath("$.meta.totalPages").value(2));
    }

    @Test
    void filtersByUnreadAndType() throws Exception {
        call(patch("/api/v1/notifications/" + newest + "/read")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(newest))
                .andExpect(jsonPath("$.data.read").value(true));
        call(get("/api/v1/notifications?unreadOnly=true"))
                .andExpect(jsonPath("$.data[*].id", contains((int) middle, (int) oldest)));
        call(get("/api/v1/notifications?type=STREAK_AT_RISK"))
                .andExpect(jsonPath("$.data[*].id", contains((int) newest, (int) oldest)));
        call(get("/api/v1/notifications?unreadOnly=true&type=STREAK_AT_RISK"))
                .andExpect(jsonPath("$.data[*].id", contains((int) oldest)))
                .andExpect(jsonPath("$.meta.totalElements").value(1));
        call(get("/api/v1/notifications?type=OTHER")).andExpect(status().isBadRequest());
        call(get("/api/v1/notifications?size=0")).andExpect(status().isBadRequest());
    }

    @Test
    void marksOneThenAllAsRead() throws Exception {
        call(get("/api/v1/notifications/unread-count")).andExpect(jsonPath("$.data.unreadCount").value(3));
        call(patch("/api/v1/notifications/" + middle + "/read")).andExpect(status().isOk());
        call(patch("/api/v1/notifications/" + middle + "/read")).andExpect(status().isOk());
        call(get("/api/v1/notifications/unread-count")).andExpect(jsonPath("$.data.unreadCount").value(2));
        call(patch("/api/v1/notifications/read-all")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.updatedCount").value(2));
        call(get("/api/v1/notifications/unread-count")).andExpect(jsonPath("$.data.unreadCount").value(0));
    }

    @Test
    void someoneElsesNotificationLooksMissing() throws Exception {
        long stranger = NEXT_USER_ID.incrementAndGet();
        long theirs = insert(stranger, NotificationType.STREAK_AT_RISK, 1, "2026-12-30T01:00:00Z");
        call(patch("/api/v1/notifications/" + theirs + "/read")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
        call(patch("/api/v1/notifications/read-all")).andExpect(jsonPath("$.data.updatedCount").value(3));
        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .header("Authorization", "Bearer " + TestJwt.member(stranger)))
                .andExpect(jsonPath("$.data.unreadCount").value(1));
    }

    @Test
    void requiresLogin() throws Exception {
        mockMvc.perform(get("/api/v1/notifications")).andExpect(status().isUnauthorized());
    }

    private long insert(long userId, NotificationType type, long refId, String createdAt) {
        return repository.insert(userId, type, refId, LocalDate.of(2026, 12, 30), "Tiêu đề", "Nội dung",
                Instant.parse(createdAt)).orElseThrow().id();
    }

    private ResultActions call(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.header("Authorization", "Bearer " + TestJwt.member(user)));
    }
}
