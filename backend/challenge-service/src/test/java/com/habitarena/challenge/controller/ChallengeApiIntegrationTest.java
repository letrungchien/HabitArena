package com.habitarena.challenge.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitarena.challenge.MySqlContainerConfig;
import com.habitarena.challenge.RedisContainerConfig;
import com.habitarena.challenge.client.AuthUserClient;
import com.habitarena.challenge.client.AuthUserClient.UserSummary;
import com.habitarena.challenge.client.HabitClient;
import com.habitarena.challenge.event.CheckInCompleted;
import com.habitarena.challenge.service.ChallengeService;
import com.habitarena.challenge.service.LeaderboardService;
import com.habitarena.challenge.service.XpService;
import com.habitarena.challenge.support.TestJwt;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.client.ResourceAccessException;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * T053, T054, T055 (US-07.1 → US-07.5, TC-09): API thử thách trên MySQL và Redis thật, chỉ auth-service và
 * habit-service là giả. Mỗi test dùng userId mới. Không có Docker thì tự bỏ qua.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({MySqlContainerConfig.class, RedisContainerConfig.class})
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("it")
class ChallengeApiIntegrationTest {

    private static final String API = "/api/v1/challenges";
    private static final String VIETNAM = "Asia/Ho_Chi_Minh";
    /** 18:30 ngày 29/12 theo UTC = 01:30 ngày 30/12 ở Việt Nam. */
    private static final Instant NOW = Instant.parse("2026-12-29T18:30:00Z");
    private static final long HABIT = 12;
    private static final long OTHER_HABIT = 13;
    private static final long INVALID_HABIT = 99;
    private static final AtomicLong NEXT_USER_ID = new AtomicLong(50_000);

    @MockitoBean
    private Clock clock;
    @MockitoBean
    private AuthUserClient authUserClient;
    @MockitoBean
    private HabitClient habitClient;
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private StringRedisTemplate redis;
    @Autowired
    private ChallengeService challengeService;
    @Autowired
    private XpService xpService;
    @Autowired
    private LeaderboardService leaderboardService;

    private long host;
    private long member;

    @BeforeEach
    void setUp() {
        host = NEXT_USER_ID.incrementAndGet();
        member = NEXT_USER_ID.incrementAndGet();
        when(clock.instant()).thenReturn(NOW);
        when(authUserClient.findSummaries(any())).thenAnswer(call -> call.<Collection<Long>>getArgument(0).stream()
                .map(id -> new UserSummary(id, "Tên " + id, null)).toList());
        when(habitClient.isActiveHabitOf(anyLong(), anyLong())).thenReturn(true);
        when(habitClient.isActiveHabitOf(eq(INVALID_HABIT), anyLong())).thenReturn(false);
    }

    // ---------------------------------------------------------------- T053: tạo

    @Test
    void anyMemberCanCreateAndBecomesHost() throws Exception {
        Map<String, Object> body = body("2026-12-30", "2027-01-28");
        body.put("title", "  30 Ngày Đọc Sách  ");
        body.put("linkedHabitId", HABIT);
        JsonNode created = data(send(host, post(API), body).andExpect(status().isCreated()));

        assertThat(created.at("/title").asText()).isEqualTo("30 Ngày Đọc Sách");
        assertThat(created.at("/hostUserId").asLong()).isEqualTo(host);
        assertThat(created.at("/hostDisplayName").asText()).isEqualTo("Tên " + host);
        assertThat(created.at("/status").asText()).isEqualTo("ACTIVE");
        assertThat(created.at("/myRole").asText()).isEqualTo("HOST");
        assertThat(created.at("/myLinkedHabitId").asLong()).isEqualTo(HABIT);
        assertThat(created.at("/participantCount").asInt()).isEqualTo(1);
        assertThat(created.at("/inviteCode").asText()).matches("[A-HJ-NP-Z2-9]{4}-[A-HJ-NP-Z2-9]{4}");
        assertThat(created.at("/startDate").asText()).isEqualTo("2026-12-30");
        assertThat(created.at("/createdAt").asText()).isEqualTo("2026-12-29T18:30:00Z");
    }

    @Test
    void todayFollowsTheHostsTimezone() throws Exception {
        // 29/12 đã qua ở Việt Nam nhưng vẫn là hôm nay ở New York
        send(host, post(API), body("2026-12-29", "2027-01-05")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[0].field").value("startDate"));
        String newYork = TestJwt.memberOf(member, "America/New_York");
        JsonNode created = data(send(newYork, post(API), body("2026-12-29", "2027-01-05"))
                .andExpect(status().isCreated()));
        assertThat(created.at("/status").asText()).isEqualTo("ACTIVE");

        assertThat(data(create(host, "2026-12-31", "2027-01-05")).at("/status").asText()).isEqualTo("UPCOMING");
    }

    @Test
    void rejectsInvalidInput() throws Exception {
        for (String field : List.of("title", "targetRule", "startDate", "endDate")) {
            Map<String, Object> body = body("2026-12-30", "2027-01-05");
            body.remove(field);
            send(host, post(API), body).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.details[0].field").value(field));
        }
        send(host, post(API), body("2027-01-05", "2027-01-04")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[0].field").value("endDate"));
        Map<String, Object> badHabit = body("2026-12-30", "2027-01-05");
        badHabit.put("linkedHabitId", INVALID_HABIT);
        expectError(send(host, post(API), badHabit), 400, "INVALID_LINKED_HABIT");
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM challenges WHERE host_user_id = ?",
                Integer.class, host)).isZero();
        mockMvc.perform(get(API)).andExpect(status().isUnauthorized());
    }

    @Test
    void fourthOpenChallengeIsRejectedUntilOneIsCancelled() throws Exception {
        long first = createId(host);
        create(host, "2027-02-01", "2027-02-05");
        createId(host);
        expectError(create(host, "2026-12-30", "2027-01-05"), 409, "ACTIVE_CHALLENGE_LIMIT_REACHED");
        send(host, post(API + "/" + first + "/cancel")).andExpect(status().isOk());
        create(host, "2026-12-30", "2027-01-05").andExpect(status().isCreated());
    }

    @Test
    void concurrentCreatesCannotPassTheLimit() throws Exception {
        List<Integer> statuses = concurrently(8, () -> create(host, "2026-12-30", "2027-01-05")
                .andReturn().getResponse().getStatus());
        assertThat(statuses).filteredOn(code -> code == 201).hasSize(3);
        assertThat(statuses).filteredOn(code -> code == 409).hasSize(5);
    }

    // ---------------------------------------------------------------- T053: sửa, hủy, trạng thái

    @Test
    void hostUpdatesAndStartDateIsLockedOnceStarted() throws Exception {
        long id = data(create(host, "2027-01-02", "2027-01-05")).at("/id").asLong();
        JsonNode moved = data(send(host, put(API + "/" + id), body("2026-12-30", "2027-01-10"))
                .andExpect(status().isOk()));
        assertThat(moved.at("/status").asText()).isEqualTo("ACTIVE");
        assertThat(moved.at("/endDate").asText()).isEqualTo("2027-01-10");

        send(host, put(API + "/" + id), body("2026-12-31", "2027-01-10")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[0].field").value("startDate"));

        // Vài ngày sau vẫn sửa được dù ngày bắt đầu đã ở quá khứ, nhưng không lùi ngày kết thúc về quá khứ
        when(clock.instant()).thenReturn(Instant.parse("2027-01-05T03:00:00Z"));
        send(host, put(API + "/" + id), body("2026-12-30", "2027-01-05")).andExpect(status().isOk());
        send(host, put(API + "/" + id), body("2026-12-30", "2027-01-04")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[0].field").value("endDate"));
    }

    @Test
    void onlyHostCanChangeTheChallenge() throws Exception {
        JsonNode challenge = data(create(host, "2026-12-30", "2027-01-05"));
        String url = API + "/" + challenge.at("/id").asLong();
        join(member, challenge.at("/inviteCode").asText(), HABIT).andExpect(status().isOk());
        for (String token : List.of(TestJwt.member(member), TestJwt.admin())) {
            expectError(send(token, put(url), body("2026-12-30", "2027-01-06")), 403, "NOT_RESOURCE_OWNER");
            expectError(send(token, post(url + "/cancel"), null), 403, "NOT_RESOURCE_OWNER");
            expectError(send(token, post(url + "/invite-code"), null), 403, "NOT_RESOURCE_OWNER");
        }
        expectError(send(host, post(API + "/999999/cancel")), 404, "RESOURCE_NOT_FOUND");
    }

    @Test
    void cancelledChallengeIsFrozenButStillVisible() throws Exception {
        JsonNode challenge = data(create(host, "2026-12-30", "2027-01-05"));
        long id = challenge.at("/id").asLong();
        String code = challenge.at("/inviteCode").asText();
        join(member, code, HABIT).andExpect(status().isOk());
        checkIn(member, HABIT, "2026-12-30", 10);
        send(host, post(API + "/" + id + "/cancel")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"));

        checkIn(member, HABIT, "2026-12-31", 10);
        send(member, get(API + "/" + id + "/leaderboard")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.me.totalXp").value(10));
        expectError(send(host, post(API + "/" + id + "/cancel")), 409, "CHALLENGE_CLOSED");
        expectError(send(host, post(API + "/" + id + "/invite-code")), 409, "CHALLENGE_CLOSED");
        expectError(send(host, put(API + "/" + id), body("2026-12-30", "2027-01-09")), 409, "CHALLENGE_CLOSED");
        expectError(join(NEXT_USER_ID.incrementAndGet(), code, HABIT), 409, "CHALLENGE_CLOSED");
        expectError(send(member, patch(API + "/" + id + "/participants/me"), Map.of("linkedHabitId", 13)), 409,
                "CHALLENGE_CLOSED");
    }

    @Test
    void jobChangesStatusAtMidnightOfTheHost() throws Exception {
        long id = data(create(host, "2026-12-31", "2027-01-01")).at("/id").asLong();
        long cancelled = createId(host);
        send(host, post(API + "/" + cancelled + "/cancel")).andExpect(status().isOk());

        assertThat(statusAfterJobAt("2026-12-30T16:59:59Z", id)).isEqualTo("UPCOMING");
        assertThat(statusAfterJobAt("2026-12-30T17:00:00Z", id)).isEqualTo("ACTIVE");
        assertThat(statusAfterJobAt("2027-01-01T16:59:59Z", id)).isEqualTo("ACTIVE");
        assertThat(statusAfterJobAt("2027-01-01T17:00:00Z", id)).isEqualTo("COMPLETED");
        assertThat(statusAfterJobAt("2027-02-01T00:00:00Z", cancelled)).isEqualTo("CANCELLED");

        // Service tắt suốt thời gian diễn ra: chuyển thẳng sang COMPLETED
        when(clock.instant()).thenReturn(NOW);
        long missed = data(create(host, "2026-12-31", "2027-01-01")).at("/id").asLong();
        assertThat(statusAfterJobAt("2027-02-01T00:00:00Z", missed)).isEqualTo("COMPLETED");
    }

    @Test
    void endedChallengeIsClosedEvenBeforeTheJobRuns() throws Exception {
        JsonNode challenge = data(create(host, "2026-12-30", "2026-12-30"));
        when(clock.instant()).thenReturn(Instant.parse("2026-12-30T17:00:00Z"));
        expectError(join(member, challenge.at("/inviteCode").asText(), HABIT), 409, "CHALLENGE_CLOSED");
        send(host, get(API + "/" + challenge.at("/id").asLong()))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));
    }

    // ---------------------------------------------------------------- T054: tham gia, rời, mã mời

    @Test
    void joinsByInviteCodeAndCannotJoinTwice() throws Exception {
        String code = data(create(host, "2026-12-30", "2027-01-05")).at("/inviteCode").asText();
        JsonNode joined = data(join(member, "  " + code.toLowerCase() + " ", HABIT).andExpect(status().isOk()));
        assertThat(joined.at("/myRole").asText()).isEqualTo("MEMBER");
        assertThat(joined.at("/myLinkedHabitId").asLong()).isEqualTo(HABIT);
        assertThat(joined.at("/participantCount").asInt()).isEqualTo(2);
        assertThat(joined.at("/inviteCode").isNull()).isTrue();

        expectError(join(member, code, HABIT), 409, "ALREADY_JOINED_CHALLENGE");
        expectError(join(host, code, HABIT), 409, "ALREADY_JOINED_CHALLENGE");
        long other = NEXT_USER_ID.incrementAndGet();
        expectError(join(other, "KHONG-CO", HABIT), 404, "INVITE_CODE_NOT_FOUND");
        expectError(join(other, code, INVALID_HABIT), 400, "INVALID_LINKED_HABIT");
        send(other, post(API + "/join"), Map.of("inviteCode", code)).andExpect(status().isBadRequest());
    }

    @Test
    void habitServiceDownMeansServiceUnavailable() throws Exception {
        String code = data(create(host, "2026-12-30", "2027-01-05")).at("/inviteCode").asText();
        when(habitClient.isActiveHabitOf(anyLong(), anyLong())).thenThrow(new ResourceAccessException("down"));
        expectError(join(member, code, HABIT), 503, "SERVICE_UNAVAILABLE");
    }

    @Test
    void concurrentJoinsAddOneMember() throws Exception {
        JsonNode challenge = data(create(host, "2026-12-30", "2027-01-05"));
        String code = challenge.at("/inviteCode").asText();
        List<Integer> statuses = concurrently(6,
                () -> join(member, code, HABIT).andReturn().getResponse().getStatus());
        assertThat(statuses).filteredOn(status -> status == 200).hasSize(1);
        assertThat(statuses).filteredOn(status -> status == 409).hasSize(5);
        send(host, get(API + "/" + challenge.at("/id").asLong()))
                .andExpect(jsonPath("$.data.participantCount").value(2));
    }

    @Test
    void newInviteCodeReplacesTheOldOne() throws Exception {
        JsonNode challenge = data(create(host, "2026-12-30", "2027-01-05"));
        String oldCode = challenge.at("/inviteCode").asText();
        String newCode = data(send(host, post(API + "/" + challenge.at("/id").asLong() + "/invite-code"))
                .andExpect(status().isOk())).at("/inviteCode").asText();
        assertThat(newCode).isNotEqualTo(oldCode);
        expectError(join(member, oldCode, HABIT), 404, "INVITE_CODE_NOT_FOUND");
        join(member, newCode, HABIT).andExpect(status().isOk());
    }

    @Test
    void leavingStopsXpAndRemovesFromTheBoardAndRejoiningKeepsXp() throws Exception {
        JsonNode challenge = data(create(host, "2026-12-30", "2027-01-05"));
        long id = challenge.at("/id").asLong();
        String code = challenge.at("/inviteCode").asText();
        join(member, code, HABIT).andExpect(status().isOk());
        checkIn(member, HABIT, "2026-12-30", 10);
        assertThat(boardMembers(id)).containsExactlyInAnyOrder(host, member);

        expectError(send(host, post(API + "/" + id + "/leave")), 409, "HOST_CANNOT_LEAVE");
        send(member, post(API + "/" + id + "/leave")).andExpect(status().isNoContent());
        assertThat(boardMembers(id)).containsExactly(host);
        expectError(send(member, post(API + "/" + id + "/leave")), 403, "NOT_CHALLENGE_MEMBER");
        expectError(send(member, get(API + "/" + id)), 403, "NOT_CHALLENGE_MEMBER");
        checkIn(member, HABIT, "2026-12-31", 10);
        send(host, get(API + "/" + id + "/participants").param("status", "LEFT")).andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].totalXp").value(10))
                .andExpect(jsonPath("$.data[0].leftAt").value("2026-12-29T18:30:00Z"));

        join(member, code, OTHER_HABIT).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.myLinkedHabitId").value(OTHER_HABIT));
        assertThat(redis.opsForZSet().score("leaderboard:challenge:" + id, String.valueOf(member))).isEqualTo(10);
        assertThat(jdbcTemplate.queryForMap("SELECT left_at, current_streak FROM challenge_participants "
                + "WHERE challenge_id = ? AND user_id = ?", id, member).values()).containsOnlyNulls();
    }

    @Test
    void changingTheLinkedHabitMovesLaterXpToTheNewHabit() throws Exception {
        JsonNode challenge = data(create(host, "2026-12-30", "2027-01-05"));
        long id = challenge.at("/id").asLong();
        String mine = API + "/" + id + "/participants/me";
        join(member, challenge.at("/inviteCode").asText(), HABIT).andExpect(status().isOk());
        checkIn(member, HABIT, "2026-12-30", 10);
        // Gắn lại đúng thói quen cũ thì không mất streak
        send(member, patch(mine), Map.of("linkedHabitId", HABIT)).andExpect(status().isOk());
        assertThat(streakOf(id, member)).isEqualTo(1);

        send(member, patch(mine), Map.of("linkedHabitId", OTHER_HABIT)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.linkedHabitId").value(OTHER_HABIT))
                .andExpect(jsonPath("$.data.totalXp").value(10));
        assertThat(streakOf(id, member)).isNull();
        checkIn(member, HABIT, "2026-12-31", 100);
        // Đổi thói quen rồi check-in lại trong cùng ngày thì không được thêm XP
        checkIn(member, OTHER_HABIT, "2026-12-30", 50);
        checkIn(member, OTHER_HABIT, "2026-12-31", 20);
        send(member, patch(mine), Map.of("linkedHabitId", OTHER_HABIT))
                .andExpect(jsonPath("$.data.totalXp").value(30));

        expectError(send(member, patch(mine), Map.of("linkedHabitId", INVALID_HABIT)), 400, "INVALID_LINKED_HABIT");
        expectError(send(NEXT_USER_ID.incrementAndGet(), patch(mine), Map.of("linkedHabitId", HABIT)), 403,
                "NOT_CHALLENGE_MEMBER");
    }

    // ---------------------------------------------------------------- T055: danh sách, thành viên

    @Test
    void listsHostedAndJoinedChallenges() throws Exception {
        long hosted = createId(host);
        long cancelled = createId(host);
        send(host, post(API + "/" + cancelled + "/cancel")).andExpect(status().isOk());
        JsonNode others = data(create(member, "2026-12-30", "2027-01-05"));
        long joined = others.at("/id").asLong();
        join(host, others.at("/inviteCode").asText(), HABIT).andExpect(status().isOk());
        createId(member);

        expectIds(send(host, get(API)), joined, cancelled, hosted);
        expectIds(send(host, get(API).param("scope", "hosted")), cancelled, hosted);
        expectIds(send(host, get(API).param("scope", "hosted").param("status", "ACTIVE")), hosted);
        expectIds(send(host, get(API).param("scope", "joined")), joined);
        expectIds(send(host, get(API).param("size", "2").param("page", "1")), hosted)
                .andExpect(jsonPath("$.meta.totalElements").value(3))
                .andExpect(jsonPath("$.meta.totalPages").value(2));
        for (String[] bad : new String[][]{{"scope", "mine"}, {"status", "OPEN"}, {"size", "101"}, {"page", "-1"}}) {
            send(host, get(API).param(bad[0], bad[1])).andExpect(status().isBadRequest());
        }
    }

    @Test
    void participantsShowProgressAndHideOthersHabits() throws Exception {
        JsonNode challenge = data(create(host, "2026-12-30", "2027-01-05"));
        long id = challenge.at("/id").asLong();
        String url = API + "/" + id + "/participants";
        long third = NEXT_USER_ID.incrementAndGet();
        join(member, challenge.at("/inviteCode").asText(), HABIT).andExpect(status().isOk());
        join(third, challenge.at("/inviteCode").asText(), OTHER_HABIT).andExpect(status().isOk());
        checkIn(member, HABIT, "2026-12-30", 10);
        checkIn(member, HABIT, "2026-12-31", 11);

        send(member, get(url)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].userId", contains((int) host, (int) member, (int) third)))
                .andExpect(jsonPath("$.data[*].roleInChallenge", contains("HOST", "MEMBER", "MEMBER")))
                .andExpect(jsonPath("$.data[1].displayName").value("Tên " + member))
                .andExpect(jsonPath("$.data[1].totalXp").value(21))
                .andExpect(jsonPath("$.data[1].checkInDays").value(2))
                .andExpect(jsonPath("$.data[1].linkedHabitId").value(HABIT))
                .andExpect(jsonPath("$.data[2].linkedHabitId").isEmpty())
                .andExpect(jsonPath("$.data[2].checkInDays").value(0));
        send(host, get(url)).andExpect(jsonPath("$.data[2].linkedHabitId").value(OTHER_HABIT));

        long outsider = NEXT_USER_ID.incrementAndGet();
        expectError(send(outsider, get(url)), 403, "NOT_CHALLENGE_MEMBER");
        expectError(send(outsider, get(API + "/" + id)), 403, "NOT_CHALLENGE_MEMBER");
        expectError(send(host, get(API + "/999999/participants")), 404, "RESOURCE_NOT_FOUND");
    }

    // ---------------------------------------------------------------- Hỗ trợ

    private static Map<String, Object> body(String startDate, String endDate) {
        return new HashMap<>(Map.of("title", "Đọc sách", "targetRule", "Tối thiểu 5 ngày/tuần",
                "startDate", startDate, "endDate", endDate));
    }

    private ResultActions create(long user, String startDate, String endDate) throws Exception {
        return send(user, post(API), body(startDate, endDate));
    }

    private long createId(long user) throws Exception {
        return data(create(user, "2026-12-30", "2027-01-05").andExpect(status().isCreated())).at("/id").asLong();
    }

    private ResultActions join(long user, String inviteCode, long habitId) throws Exception {
        return send(user, post(API + "/join"), Map.of("inviteCode", inviteCode, "linkedHabitId", habitId));
    }

    private ResultActions send(long user, MockHttpServletRequestBuilder request) throws Exception {
        return send(user, request, null);
    }

    private ResultActions send(long user, MockHttpServletRequestBuilder request, Object body) throws Exception {
        return send(TestJwt.memberOf(user, VIETNAM), request, body);
    }

    private ResultActions send(String token, MockHttpServletRequestBuilder request, Object body) throws Exception {
        request.header("Authorization", "Bearer " + token);
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body));
        }
        return mockMvc.perform(request);
    }

    private JsonNode data(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsByteArray()).at("/data");
    }

    private static void expectError(ResultActions result, int status, String code) throws Exception {
        result.andExpect(status().is(status)).andExpect(jsonPath("$.error.code").value(code));
    }

    private static ResultActions expectIds(ResultActions result, long... ids) throws Exception {
        Integer[] expected = new Integer[ids.length];
        for (int i = 0; i < ids.length; i++) {
            expected[i] = (int) ids[i];
        }
        return result.andExpect(status().isOk()).andExpect(jsonPath("$.data[*].id", contains(expected)));
    }

    /** Như CheckInCompletedListener khi nhận một event mới. */
    private void checkIn(long user, long habitId, String localDate, int xp) {
        String eventId = UUID.randomUUID().toString();
        xpService.awardCheckIn(eventId, "challenge-xp", new CheckInCompleted(1L, habitId, "Đọc sách", user, null,
                LocalDate.parse(localDate), 30, true, 1, xp, 0));
        leaderboardService.refreshAfterEvent(eventId, user);
    }

    private List<Long> boardMembers(long challengeId) {
        return redis.opsForZSet().range("leaderboard:challenge:" + challengeId, 0, -1).stream()
                .map(Long::valueOf).toList();
    }

    private Integer streakOf(long challengeId, long user) {
        return jdbcTemplate.queryForObject("SELECT current_streak FROM challenge_participants "
                + "WHERE challenge_id = ? AND user_id = ?", Integer.class, challengeId, user);
    }

    private String statusAfterJobAt(String instant, long challengeId) {
        when(clock.instant()).thenReturn(Instant.parse(instant));
        challengeService.updateStatuses();
        return jdbcTemplate.queryForObject("SELECT status FROM challenges WHERE id = ?", String.class, challengeId);
    }

    private static <T> List<T> concurrently(int times, Callable<T> task) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(times);
        try {
            List<T> results = new ArrayList<>();
            for (Future<T> future : pool.invokeAll(java.util.Collections.nCopies(times, task), 60, TimeUnit.SECONDS)) {
                results.add(future.get());
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }
}
