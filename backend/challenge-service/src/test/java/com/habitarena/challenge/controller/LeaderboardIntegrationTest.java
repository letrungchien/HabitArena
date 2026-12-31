package com.habitarena.challenge.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitarena.challenge.MySqlContainerConfig;
import com.habitarena.challenge.RedisContainerConfig;
import com.habitarena.challenge.client.AuthUserClient;
import com.habitarena.challenge.client.AuthUserClient.UserSummary;
import com.habitarena.challenge.event.CheckInCompleted;
import com.habitarena.challenge.exception.BusinessException;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.client.ResourceAccessException;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * T050, T051, T052 (US-08.2, US-08.3, TC-11): bảng xếp hạng trên MySQL và Redis thật, chỉ auth-service là giả.
 * Không có Docker thì tự bỏ qua.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({MySqlContainerConfig.class, RedisContainerConfig.class})
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("it")
class LeaderboardIntegrationTest {

    private static final long HABIT = 12;
    private static final AtomicLong NEXT_USER_ID = new AtomicLong(1_000);
    /** Mỗi ngày chỉ được cộng XP một lần nên mỗi check-in dùng một ngày khác. */
    private static final AtomicLong NEXT_DAY = new AtomicLong();

    @MockitoBean
    private AuthUserClient authUserClient;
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
    @Autowired
    private XpService xpService;
    @Autowired
    private LeaderboardService leaderboardService;

    private long challenge;

    @BeforeEach
    void setUp() {
        challenge = challenge("ACTIVE");
        when(authUserClient.findSummaries(any())).thenAnswer(call -> call.<Collection<Long>>getArgument(0).stream()
                .map(id -> new UserSummary(id, "Tên " + id, null)).toList());
    }

    // ---------------------------------------------------------------- Xem bảng

    @Test
    void ranksMembersTheSameFromBothSources() throws Exception {
        long first = join();
        long tiedA = join();
        long tiedB = join();
        long noXp = join();
        checkIn(first, 30, 7);
        checkIn(tiedA, 20, 2);
        checkIn(tiedB, 20, 3);

        JsonNode fromMySql = board(first, 20);
        JsonNode fromRedis = board(first, 20);
        assertThat(fromMySql.at("/source").asText()).isEqualTo("MYSQL_FALLBACK");
        assertThat(fromRedis.at("/source").asText()).isEqualTo("REDIS");
        assertThat(fromRedis.at("/entries")).isEqualTo(fromMySql.at("/entries"));
        assertThat(fromRedis.at("/me")).isEqualTo(fromMySql.at("/me"));

        JsonNode entries = fromRedis.at("/entries");
        assertThat(entries.findValuesAsText("userId")).startsWith(String.valueOf(first))
                .endsWith(String.valueOf(noXp)).hasSize(4);
        // Bằng điểm thì cùng hạng, người kế tiếp nhảy hạng
        assertThat(entries.findValuesAsText("rank")).containsExactly("1", "2", "2", "4");
        assertThat(entries.findValuesAsText("totalXp")).containsExactly("30", "20", "20", "0");
        assertThat(entries.at("/0/displayName").asText()).isEqualTo("Tên " + first);
        assertThat(entries.at("/0/currentStreak").asInt()).isEqualTo(7);
        assertThat(entries.at("/3/currentStreak").isNull()).isTrue();
    }

    @Test
    void alwaysIncludesViewerOutsideTheTop() throws Exception {
        long top = join();
        long second = join();
        long tiedSecond = join();
        checkIn(top, 30, 1);
        checkIn(second, 10, 1);
        checkIn(tiedSecond, 10, 1);
        for (String source : List.of("MYSQL_FALLBACK", "REDIS")) {
            JsonNode board = board(second, 1);
            assertThat(board.at("/source").asText()).isEqualTo(source);
            assertThat(board.at("/entries").findValuesAsText("userId")).containsExactly(String.valueOf(top));
            assertThat(board.at("/me/userId").asLong()).isEqualTo(second);
            assertThat(board.at("/me/rank").asInt()).isEqualTo(2);
            assertThat(board.at("/me/totalXp").asInt()).isEqualTo(10);
        }
    }

    @Test
    void onlyHostAndParticipantsCanView() throws Exception {
        long member = join();
        long left = join();
        checkIn(left, 20, 1);
        jdbcTemplate.update("UPDATE challenge_participants SET status = 'LEFT' WHERE challenge_id = ? AND user_id = ?",
                challenge, left);

        // Người đã rời vẫn xem được nhưng không còn trên bảng
        JsonNode board = board(left, 20);
        assertThat(board.at("/entries").findValuesAsText("userId")).containsExactly(String.valueOf(member));
        assertThat(board.at("/me").isNull()).isTrue();

        long host = jdbcTemplate.queryForObject("SELECT host_user_id FROM challenges WHERE id = ?", Long.class,
                challenge);
        request(challenge, host, "20").andExpect(status().isOk());
        request(challenge, NEXT_USER_ID.incrementAndGet(), "20").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("NOT_CHALLENGE_MEMBER"));
        request(999_999, member, "20").andExpect(status().isNotFound());
        request(challenge, member, "0").andExpect(status().isBadRequest());
        request(challenge, member, "101").andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/challenges/" + challenge + "/leaderboard")).andExpect(status().isUnauthorized());
    }

    @Test
    void memberWhoJoinedAfterTheBoardWasBuiltSeesThemselves() throws Exception {
        board(join(), 20);
        long newcomer = join();
        assertThat(board(newcomer, 20).at("/me/userId").asLong()).isEqualTo(newcomer);
        assertThat(board(newcomer, 20).at("/source").asText()).isEqualTo("REDIS");
    }

    @Test
    void namesAreCachedAndMissingNamesDoNotBreakTheBoard() throws Exception {
        long user = join();
        reset(authUserClient);
        when(authUserClient.findSummaries(any())).thenThrow(new ResourceAccessException("auth-service down"));
        assertThat(board(user, 20).at("/me/displayName").asText()).isEqualTo("Thành viên");

        reset(authUserClient);
        when(authUserClient.findSummaries(any())).thenReturn(List.of(new UserSummary(user, "Minh Anh", "a.png")));
        for (int i = 0; i < 2; i++) {
            JsonNode me = board(user, 20).at("/me");
            assertThat(me.at("/displayName").asText()).isEqualTo("Minh Anh");
            assertThat(me.at("/avatarUrl").asText()).isEqualTo("a.png");
        }
        verify(authUserClient, times(1)).findSummaries(any());
        assertThat(redis.getExpire("user-summary:" + user, TimeUnit.SECONDS)).isBetween(1L, 300L);
    }

    // ---------------------------------------------------------------- Cộng điểm

    @Test
    void checkInMovesPointsInRedisWithoutRebuilding() throws Exception {
        long user = join();
        board(user, 20);
        checkIn(user, 20, 1);
        checkIn(user, 21, 2);
        JsonNode board = board(user, 20);
        assertThat(board.at("/source").asText()).isEqualTo("REDIS");
        assertThat(board.at("/me/totalXp").asInt()).isEqualTo(41);
    }

    @Test
    void updateDoesNotCreateABoardWithOnlyOneMember() throws Exception {
        long user = join();
        long other = join();
        checkIn(other, 20, 1);
        checkIn(user, 20, 1);
        assertThat(redis.hasKey(key())).isFalse();
        assertThat(board(user, 20).at("/entries")).hasSize(2);
    }

    @Test
    void redeliveryFillsTheGapLeftByACrashAndNeverAddsTwice() {
        long user = join();
        leaderboardService.reconcile(challenge);
        // Service dừng sau khi MySQL commit, trước khi ghi Redis
        String eventId = UUID.randomUUID().toString();
        xpService.awardCheckIn(eventId, "challenge-xp", payload(user, 20, 1));
        assertThat(pointsInRedis()).containsEntry(user, 0L);
        for (int i = 0; i < 3; i++) {
            xpService.awardCheckIn(eventId, "challenge-xp", payload(user, 20, 1));
            leaderboardService.refreshAfterEvent(eventId, user);
            assertThat(pointsInRedis()).containsEntry(user, 20L);
        }
        assertThat(pointsInRedis()).isEqualTo(pointsInMySql());
    }

    @Test
    void concurrentCheckInsAndReconcilesEndWithExactPoints() throws Exception {
        List<Long> users = List.of(join(), join(), join(), join());
        leaderboardService.reconcile(challenge);
        AtomicBoolean done = new AtomicBoolean();
        ExecutorService pool = Executors.newFixedThreadPool(6);
        try {
            List<Future<?>> reconciles = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                reconciles.add(pool.submit(() -> {
                    while (!done.get()) {
                        try {
                            leaderboardService.reconcile(challenge);
                        } catch (BusinessException busy) {
                            // Bảng thay đổi liên tục: lần đối soát này bỏ cuộc, không được làm sai điểm
                        }
                    }
                }));
            }
            List<Future<?>> checkIns = new ArrayList<>();
            for (long user : users) {
                checkIns.add(pool.submit(() -> {
                    for (int i = 0; i < 40; i++) {
                        checkIn(user, 20, i);
                    }
                }));
            }
            for (Future<?> future : checkIns) {
                future.get(60, TimeUnit.SECONDS);
            }
            done.set(true);
            for (Future<?> future : reconciles) {
                future.get(30, TimeUnit.SECONDS);
            }
        } finally {
            done.set(true);
            pool.shutdownNow();
        }
        // Đọc qua API: nếu có lần ghi nào bỏ cuộc thì lần đọc này phải tự sửa
        assertThat(board(users.get(0), 20).at("/entries").findValuesAsText("totalXp"))
                .containsExactly("800", "800", "800", "800");
        assertThat(pointsInRedis()).isEqualTo(pointsInMySql());
    }

    // ---------------------------------------------------------------- Redis lỗi

    @Test
    void redisOutageFallsBackAndPointsEarnedMeanwhileAreNotLost() throws Exception {
        long user = join();
        checkIn(user, 20, 1);
        board(user, 20);
        var docker = redisContainer.getDockerClient();
        docker.pauseContainerCmd(redisContainer.getContainerId()).exec();
        try {
            checkIn(user, 22, 2);
            JsonNode board = board(user, 20);
            assertThat(board.at("/source").asText()).isEqualTo("MYSQL_FALLBACK");
            assertThat(board.at("/me/totalXp").asInt()).isEqualTo(42);
            reconcile(challenge, TestJwt.admin()).andExpect(status().isServiceUnavailable());
        } finally {
            docker.unpauseContainerCmd(redisContainer.getContainerId()).exec();
        }
        // Bảng trong Redis vẫn còn điểm cũ, nhưng không được trả ra
        assertThat(board(user, 20).at("/me/totalXp").asInt()).isEqualTo(42);
        assertThat(pointsInRedis()).isEqualTo(pointsInMySql());
    }

    // ---------------------------------------------------------------- Đối soát

    @Test
    void reconcileFixesWrongMissingAndExtraMembers() throws Exception {
        long wrong = join();
        long missing = join();
        long correct = join();
        List.of(wrong, missing, correct).forEach(user -> checkIn(user, 20, 1));
        leaderboardService.reconcile(challenge);
        redis.opsForZSet().add(key(), String.valueOf(wrong), 9_999);
        redis.opsForZSet().remove(key(), String.valueOf(missing));
        redis.opsForZSet().add(key(), "999999999", 50);

        reconcile(challenge, TestJwt.admin()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.challengeId").value(challenge))
                .andExpect(jsonPath("$.data.membersSynced").value(3))
                .andExpect(jsonPath("$.data.mismatchesFixed").value(3))
                .andExpect(jsonPath("$.data.reconciledAtUtc").isNotEmpty());
        assertThat(pointsInRedis()).isEqualTo(pointsInMySql()).hasSize(3);

        reconcile(challenge, TestJwt.admin()).andExpect(jsonPath("$.data.mismatchesFixed").value(0));
        redis.delete(key());
        reconcile(challenge, TestJwt.admin()).andExpect(jsonPath("$.data.mismatchesFixed").value(3));
        assertThat(pointsInRedis()).isEqualTo(pointsInMySql());
    }

    @Test
    void onlyAdminCanReconcile() throws Exception {
        reconcile(challenge, TestJwt.member()).andExpect(status().isForbidden());
        reconcile(999_999, TestJwt.admin()).andExpect(status().isNotFound());
    }

    @Test
    void jobReconcilesActiveChallengesOnly() {
        long user = join();
        checkIn(user, 20, 1);
        long active = challenge;
        challenge = challenge("COMPLETED");
        join();
        leaderboardService.reconcileActiveChallenges();
        assertThat(redis.hasKey(key())).isFalse();
        challenge = active;
        assertThat(pointsInRedis()).isEqualTo(Map.of(user, 20L));
    }

    // ---------------------------------------------------------------- Hỗ trợ

    private long challenge(String status) {
        String inviteCode = UUID.randomUUID().toString().substring(0, 32);
        jdbcTemplate.update("INSERT INTO challenges (host_user_id, title, invite_code, target_rule, start_date, "
                        + "end_date, status) VALUES (?, 'Đọc sách', ?, 'Mỗi ngày', '2026-12-01', '2027-12-31', ?)",
                NEXT_USER_ID.incrementAndGet(), inviteCode, status);
        return jdbcTemplate.queryForObject("SELECT id FROM challenges WHERE invite_code = ?", Long.class, inviteCode);
    }

    private long join() {
        long user = NEXT_USER_ID.incrementAndGet();
        jdbcTemplate.update("INSERT INTO challenge_participants (challenge_id, user_id, linked_habit_id) "
                + "VALUES (?, ?, ?)", challenge, user, HABIT);
        return user;
    }

    /** Như CheckInCompletedListener khi nhận một event mới. */
    private void checkIn(long user, int xp, int streak) {
        String eventId = UUID.randomUUID().toString();
        xpService.awardCheckIn(eventId, "challenge-xp", payload(user, xp, streak));
        leaderboardService.refreshAfterEvent(eventId, user);
    }

    private static CheckInCompleted payload(long user, int xp, int streak) {
        LocalDate date = LocalDate.of(2026, 12, 1).plusDays(NEXT_DAY.getAndIncrement() % 365);
        return new CheckInCompleted(1L, HABIT, "Đọc sách", user, null, date, 30, true, streak, xp, 0);
    }

    private JsonNode board(long viewer, int limit) throws Exception {
        String body = request(challenge, viewer, String.valueOf(limit)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).at("/data");
    }

    private ResultActions request(long challengeId, long viewer, String limit) throws Exception {
        return mockMvc.perform(get("/api/v1/challenges/" + challengeId + "/leaderboard").param("limit", limit)
                .header("Authorization", "Bearer " + TestJwt.member(viewer)));
    }

    private ResultActions reconcile(long challengeId, String token) throws Exception {
        return mockMvc.perform(post("/api/v1/admin/challenges/" + challengeId + "/leaderboard/reconcile")
                .header("Authorization", "Bearer " + token));
    }

    private String key() {
        return "leaderboard:challenge:" + challenge;
    }

    private Map<Long, Long> pointsInRedis() {
        Map<Long, Long> points = new HashMap<>();
        redis.opsForZSet().rangeWithScores(key(), 0, -1)
                .forEach(entry -> points.put(Long.valueOf(entry.getValue()), entry.getScore().longValue()));
        return points;
    }

    /** Tính thẳng từ xp_ledger, không dùng câu truy vấn của code đang được test. */
    private Map<Long, Long> pointsInMySql() {
        Map<Long, Long> points = new HashMap<>();
        jdbcTemplate.query("SELECT user_id, SUM(delta_xp) AS total FROM xp_ledger WHERE challenge_id = ? "
                + "GROUP BY user_id", rs -> {
            points.put(rs.getLong("user_id"), rs.getLong("total"));
        }, challenge);
        return points;
    }
}
