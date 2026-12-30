package com.habitarena.challenge.event;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitarena.challenge.KafkaContainerConfig;
import com.habitarena.challenge.MySqlContainerConfig;
import com.habitarena.challenge.RedisContainerConfig;
import com.habitarena.challenge.client.AuthUserClient;
import com.habitarena.challenge.client.AuthUserClient.UserSummary;
import com.habitarena.challenge.support.StompTestClient;
import com.habitarena.challenge.support.TestJwt;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.messaging.simp.user.SimpUser;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * T057, T058, T059, T060 (US-09.1, US-09.2, TC-12, TC-13): client STOMP thật nối vào /ws, event đi qua Kafka, MySQL và Redis
 * thật; chỉ auth-service và đồng hồ là giả. Không có Docker thì tự bỏ qua.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "spring.kafka.listener.auto-startup=true")
@Import({MySqlContainerConfig.class, KafkaContainerConfig.class, RedisContainerConfig.class})
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("it")
class RealtimeIntegrationTest {

    private static final String NOTIFICATIONS = "/user/queue/notifications";
    private static final long HABIT = 12;
    private static final AtomicLong NEXT_ID = new AtomicLong(50_000);

    @MockitoBean
    private AuthUserClient authUserClient;
    @MockitoBean
    private Clock clock;
    @LocalServerPort
    private int port;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private KafkaTemplate<String, String> template;
    @Autowired
    private SimpUserRegistry userRegistry;
    @Autowired
    private TestRestTemplate rest;
    @Autowired
    private StringRedisTemplate redis;
    @Autowired
    private GenericContainer<?> redisContainer;

    private final List<StompTestClient> clients = new ArrayList<>();
    private long host;
    private long member;
    private long challenge;

    @BeforeEach
    void setUp() {
        // 21:00 giờ Việt Nam
        when(clock.instant()).thenReturn(Instant.parse("2026-12-30T14:00:05.400Z"));
        when(authUserClient.findSummaries(any())).thenAnswer(call -> call.<Collection<Long>>getArgument(0).stream()
                .map(id -> new UserSummary(id, "Tên " + id, null)).toList());
        host = NEXT_ID.incrementAndGet();
        member = NEXT_ID.incrementAndGet();
        challenge = challenge("Đọc 30 ngày");
    }

    @AfterEach
    void closeClients() {
        clients.forEach(StompTestClient::close);
    }

    // ---------------------------------------------------------------- Kết nối và quyền (T057)

    @Test
    void rejectsConnectWithoutValidToken() throws Exception {
        assertThat(connect(null).error()).isEqualTo("UNAUTHORIZED");
        assertThat(connect(TestJwt.signedWithOtherKey()).error()).isEqualTo("UNAUTHORIZED");
        assertThat(connect(TestJwt.unsigned()).error()).isEqualTo("UNAUTHORIZED");
        // Client dựa vào mã này để refresh token trước khi kết nối lại
        assertThat(connect(TestJwt.expired()).error()).isEqualTo("TOKEN_EXPIRED");
    }

    @ParameterizedTest
    @ValueSource(strings = {"leaderboard", "activity"})
    void onlyHostAndActiveMembersCanSubscribe(String channel) throws Exception {
        String topic = "/topic/challenges/" + challenge + "/" + channel;
        online(host, topic);
        online(member, topic);

        assertThat(connect(NEXT_ID.incrementAndGet()).subscribe(topic).error()).isEqualTo("NOT_CHALLENGE_MEMBER");
        jdbcTemplate.update("UPDATE challenge_participants SET status = 'LEFT' WHERE challenge_id = ? AND user_id = ?",
                challenge, member);
        assertThat(connect(member).subscribe(topic).error()).isEqualTo("NOT_CHALLENGE_MEMBER");
        assertThat(connect(host).subscribe("/topic/challenges/999999999/" + channel).error())
                .isEqualTo("NOT_CHALLENGE_MEMBER");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/topic/**", "/topic/challenges/*/activity", "/queue/notifications", "/queue/**",
            "/user/1/queue/notifications", "/topic/challenges/1/members"})
    void rejectsUnknownDestinations(String destination) throws Exception {
        assertThat(connect(member).subscribe(destination).error()).isEqualTo("FORBIDDEN");
    }

    @Test
    void clientsCannotSendMessages() throws Exception {
        String topic = "/topic/challenges/" + challenge + "/activity";
        StompTestClient listening = online(host, topic);
        StompTestClient attacker = connect(member);
        attacker.session().send(topic, "{\"type\":\"MEMBER_CHECKED_IN\"}");
        assertThat(attacker.error()).isEqualTo("FORBIDDEN");
        assertThat(listening.pending(topic)).isZero();
    }

    // ---------------------------------------------------------------- Check-in (T058)

    @Test
    void checkInIsPushedOnceToTheGroup() throws Exception {
        String activity = "/topic/challenges/" + challenge + "/activity";
        String leaderboard = "/topic/challenges/" + challenge + "/leaderboard";
        StompTestClient hostBrowser = online(host, activity, leaderboard, NOTIFICATIONS);
        StompTestClient memberBrowser = online(member, activity, leaderboard, NOTIFICATIONS);

        String eventId = UUID.randomUUID().toString();
        sendCheckIn(eventId, 901, "2026-12-30");
        assertThat(hostBrowser.next(activity)).isEqualTo(objectMapper.readTree("""
                {"type": "MEMBER_CHECKED_IN", "version": 1, "occurredAtUtc": "2026-12-30T14:00:05.400Z",
                 "data": {"challengeId": %d, "userId": %d, "displayName": "Tên %d", "habitTitle": "Đọc sách",
                          "localDate": "2026-12-30", "xpGained": 26, "currentStreak": 6}}
                """.formatted(challenge, member, member)));
        assertThat(hostBrowser.next(leaderboard)).isEqualTo(objectMapper.readTree("""
                {"type": "LEADERBOARD_UPDATED", "version": 1, "occurredAtUtc": "2026-12-30T14:00:05.400Z",
                 "data": {"challengeId": %d, "changedUserId": %d, "deltaXp": 26, "top": [
                   {"rank": 1, "userId": %d, "displayName": "Tên %d", "avatarUrl": null, "totalXp": 26,
                    "currentStreak": 6},
                   {"rank": 2, "userId": %d, "displayName": "Tên %d", "avatarUrl": null, "totalXp": 0,
                    "currentStreak": null}]}}
                """.formatted(challenge, member, member, member, host, host)));
        JsonNode notification = hostBrowser.next(NOTIFICATIONS).at("/data");
        assertThat(notification.at("/type").asText()).isEqualTo("CHALLENGE_CHECKIN");
        assertThat(notification.at("/refId").asLong()).isEqualTo(901);
        assertThat(notification.at("/title").asText()).isEqualTo("Tên " + member + " vừa check-in");
        assertThat(notification.at("/message").asText()).isEqualTo("\"Đọc sách\" trong thử thách \"Đọc 30 ngày\".");

        // Kafka giao lặp: không đẩy lần hai. Event kế tiếp cùng người dùng nên chắc chắn được xử lý sau
        sendCheckIn(eventId, 901, "2026-12-30");
        sendCheckIn(UUID.randomUUID().toString(), 902, "2026-12-31");
        assertThat(hostBrowser.next(activity).at("/data/localDate").asText()).isEqualTo("2026-12-31");
        assertThat(hostBrowser.next(leaderboard).at("/data/top/0/totalXp").asInt()).isEqualTo(52);
        assertThat(hostBrowser.next(NOTIFICATIONS).at("/data/refId").asLong()).isEqualTo(902);

        // Người check-in thấy bảng nhảy điểm nhưng không nhận thông báo về chính mình
        memberBrowser.next(leaderboard);
        assertThat(memberBrowser.pending(NOTIFICATIONS)).isZero();
        assertThat(notificationsOf(member)).isZero();
    }

    /** T060 (TC-12): sau khi đổi hạng, trình duyệt, Redis và REST phải cho cùng một kết quả. */
    @Test
    void overtakingShowsTheSameBoardInBrowserRedisAndRest() throws Exception {
        String leaderboard = "/topic/challenges/" + challenge + "/leaderboard";
        StompTestClient browser = online(member, leaderboard);
        sendCheckIn(UUID.randomUUID().toString(), 905, "2026-12-30");
        assertThat(browser.next(leaderboard).at("/data/top/0/userId").asLong()).isEqualTo(member);

        // Host bằng điểm rồi vượt lên
        sendCheckIn(UUID.randomUUID().toString(), 906, host, HABIT + 1, "2026-12-29");
        assertThat(browser.next(leaderboard).at("/data/top")).extracting(entry -> entry.at("/rank").asInt())
                .containsExactly(1, 1);
        sendCheckIn(UUID.randomUUID().toString(), 907, host, HABIT + 1, "2026-12-30");
        JsonNode top = browser.next(leaderboard).at("/data/top");
        assertThat(top).extracting(entry -> entry.at("/userId").asLong()).containsExactly(host, member);
        assertThat(top).extracting(entry -> entry.at("/rank").asInt()).containsExactly(1, 2);

        assertThat(redis.opsForZSet().reverseRange("leaderboard:challenge:" + challenge, 0, -1))
                .containsExactly(String.valueOf(host), String.valueOf(member));
        assertThat(pointsInRedis(host)).isEqualTo(52);
        assertThat(pointsInRedis(member)).isEqualTo(26);
        JsonNode board = boardOf(member);
        assertThat(board.at("/source").asText()).isEqualTo("REDIS");
        assertThat(board.at("/entries")).isEqualTo(top);
        assertThat(board.at("/me/rank").asInt()).isEqualTo(2);
    }

    /** T060: Redis lỗi thì check-in vẫn được cộng và đẩy ngay với điểm từ MySQL, Redis hồi phục thì khớp lại. */
    @Test
    void redisOutageDoesNotStopLiveUpdates() throws Exception {
        String leaderboard = "/topic/challenges/" + challenge + "/leaderboard";
        StompTestClient browser = online(host, leaderboard);
        sendCheckIn(UUID.randomUUID().toString(), 908, "2026-12-29");
        browser.next(leaderboard);

        var docker = redisContainer.getDockerClient();
        docker.pauseContainerCmd(redisContainer.getContainerId()).exec();
        try {
            sendCheckIn(UUID.randomUUID().toString(), 909, "2026-12-30");
            assertThat(browser.next(leaderboard).at("/data/top/0/totalXp").asInt()).isEqualTo(52);
        } finally {
            docker.unpauseContainerCmd(redisContainer.getContainerId()).exec();
        }
        assertThat(boardOf(host).at("/entries/0/totalXp").asInt()).isEqualTo(52);
        assertThat(pointsInRedis(member)).isEqualTo(52);
    }

    @Test
    void sharedChallengesNotifyAPersonOnlyOnce() throws Exception {
        challenge("Ôn thi");
        sendCheckIn(UUID.randomUUID().toString(), 903, "2026-12-30");
        await().atMost(Duration.ofSeconds(30)).until(() -> notificationsOf(host) > 0);
        assertThat(notificationsOf(host)).isEqualTo(1);
    }

    @Test
    void leavingStopsUpdatesOnTheOpenConnection() throws Exception {
        String activity = "/topic/challenges/" + challenge + "/activity";
        long leaver = NEXT_ID.incrementAndGet();
        join(challenge, leaver, HABIT, "MEMBER");
        StompTestClient hostBrowser = online(host, activity);
        StompTestClient leaverBrowser = online(leaver, activity, NOTIFICATIONS);

        assertThat(rest.exchange("/api/v1/challenges/" + challenge + "/leave", HttpMethod.POST,
                as(leaver), String.class).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        sendCheckIn(UUID.randomUUID().toString(), 904, "2026-12-30");
        hostBrowser.next(activity);
        // Kết nối vẫn dùng được cho thông báo cá nhân, và message này tới sau message của nhóm
        sendReminder("rem-" + leaver, leaver, "2026-12-30");
        leaverBrowser.next(NOTIFICATIONS);
        assertThat(leaverBrowser.pending(activity)).isZero();
    }

    // ---------------------------------------------------------------- Nhắc giữ chuỗi và kết nối lại (T058, T059)

    @Test
    void streakReminderIsSavedAndPushedOnlyOnce() throws Exception {
        StompTestClient browser = online(member, NOTIFICATIONS);
        String eventId = "rem-" + member + "-12-2026-12-30";
        sendReminder(eventId, member, "2026-12-30");
        sendReminder(eventId, member, "2026-12-30");
        // Cả khi eventId khác, mỗi thói quen vẫn chỉ được nhắc một lần mỗi ngày
        sendReminder(eventId + "-again", member, "2026-12-30");
        awaitProcessed(eventId + "-again");

        JsonNode pushed = browser.next(NOTIFICATIONS);
        assertThat(pushed.at("/type").asText()).isEqualTo("NOTIFICATION_CREATED");
        assertThat(pushed.at("/data/type").asText()).isEqualTo("STREAK_AT_RISK");
        assertThat(pushed.at("/data/title").asText()).isEqualTo("Sắp mất chuỗi 6 ngày!");
        assertThat(pushed.at("/data/message").asText()).isEqualTo("Còn 3 giờ để check-in \"Đọc sách\".");
        assertThat(listOf(member)).hasSize(1).first().isEqualTo(pushed.at("/data"));

        // Ngày hôm sau thì nhắc lại; message này tới ngay sau message đầu nên ở giữa không có bản trùng nào
        sendReminder(eventId + "-next", member, "2026-12-31");
        assertThat(browser.next(NOTIFICATIONS).at("/data/localDate").asText()).isEqualTo("2026-12-31");
        assertThat(browser.pending(NOTIFICATIONS)).isZero();
    }

    @Test
    void reminderIsDroppedOnceTheLocalDayIsOver() throws Exception {
        sendReminder("rem-old-" + member, member, "2026-12-29");
        awaitProcessed("rem-old-" + member);
        assertThat(notificationsOf(member)).isZero();
    }

    @Test
    void invalidReminderDoesNotBlockTheNext() throws Exception {
        send(StreakAtRiskReminder.TOPIC, member, "{\"eventId\": \"no-payload\"}");
        send(StreakAtRiskReminder.TOPIC, member, reminder("bad-zone", member, "2026-12-30")
                .replace("Asia/Ho_Chi_Minh", "Not/AZone"));
        sendReminder("rem-ok-" + member, member, "2026-12-30");
        awaitProcessed("rem-ok-" + member);
        assertThat(notificationsOf(member)).isEqualTo(1);
    }

    @Test
    void reconnectedClientCatchesUpThroughRestAndGetsNewMessages() throws Exception {
        StompTestClient browser = online(member, NOTIFICATIONS);
        browser.close();
        await().atMost(Duration.ofSeconds(10)).until(() -> userRegistry.getUser(String.valueOf(member)) == null);

        sendReminder("rem-missed-" + member, member, "2026-12-30");
        awaitProcessed("rem-missed-" + member);

        StompTestClient reconnected = online(member, NOTIFICATIONS);
        assertThat(listOf(member)).hasSize(1);
        sendReminder("rem-live-" + member, member, "2026-12-31");
        assertThat(reconnected.next(NOTIFICATIONS).at("/data/localDate").asText()).isEqualTo("2026-12-31");
        assertThat(reconnected.pending(NOTIFICATIONS)).isZero();
    }

    // ---------------------------------------------------------------- Hỗ trợ

    private StompTestClient connect(String token) {
        StompTestClient client = new StompTestClient(port, token, objectMapper);
        clients.add(client);
        return client;
    }

    private StompTestClient connect(long userId) {
        return connect(TestJwt.member(userId));
    }

    /** Kết nối, subscribe và chờ server ghi nhận xong. */
    private StompTestClient online(long userId, String... destinations) throws Exception {
        StompTestClient client = connect(userId);
        for (String destination : destinations) {
            client.subscribe(destination);
        }
        await().atMost(Duration.ofSeconds(10)).until(() -> {
            SimpUser user = userRegistry.getUser(String.valueOf(userId));
            return user != null && user.getSessions().stream()
                    .mapToInt(session -> session.getSubscriptions().size()).sum() == destinations.length;
        });
        // Registry được cập nhật sau khi frame đã vào hàng đợi của broker, broker xử lý ở luồng khác
        Thread.sleep(200);
        return client;
    }

    private long challenge(String title) {
        String inviteCode = UUID.randomUUID().toString().substring(0, 32);
        jdbcTemplate.update("INSERT INTO challenges (host_user_id, title, invite_code, target_rule, start_date, "
                + "end_date, status) VALUES (?, ?, ?, 'Mỗi ngày', '2026-12-01', '2026-12-31', 'ACTIVE')",
                host, title, inviteCode);
        long id = jdbcTemplate.queryForObject("SELECT id FROM challenges WHERE invite_code = ?", Long.class,
                inviteCode);
        join(id, host, HABIT + 1, "HOST");
        join(id, member, HABIT, "MEMBER");
        return id;
    }

    private void join(long challengeId, long userId, long habitId, String role) {
        jdbcTemplate.update("INSERT INTO challenge_participants (challenge_id, user_id, linked_habit_id, "
                + "role_in_challenge) VALUES (?, ?, ?, ?)", challengeId, userId, habitId, role);
    }

    private void sendCheckIn(String eventId, long checkInId, String localDate) throws Exception {
        sendCheckIn(eventId, checkInId, member, HABIT, localDate);
    }

    private void sendCheckIn(String eventId, long checkInId, long userId, long habitId, String localDate)
            throws Exception {
        send(CheckInCompleted.TOPIC, userId, """
                {"eventId": "%s", "eventType": "CheckInCompleted", "payloadVersion": "v1",
                 "occurredAtUtc": "2026-12-30T14:00:05Z",
                 "payload": {"checkInId": %d, "habitId": %d, "habitTitle": "Đọc sách", "userId": %d,
                             "displayName": null, "localDate": "%s", "achievedValue": 30, "completed": true,
                             "currentStreak": 6, "baseXp": 20, "streakBonusXp": 6}}
                """.formatted(eventId, checkInId, habitId, userId, localDate));
    }

    private void sendReminder(String eventId, long userId, String localDate) throws Exception {
        send(StreakAtRiskReminder.TOPIC, userId, reminder(eventId, userId, localDate));
    }

    private static String reminder(String eventId, long userId, String localDate) {
        return """
                {"eventId": "%s", "eventType": "StreakAtRiskReminder", "payloadVersion": "v1",
                 "occurredAtUtc": "2026-12-30T14:00:00Z",
                 "payload": {"userId": %d, "habitId": %d, "habitTitle": "Đọc sách", "localDate": "%s",
                             "timezoneIana": "Asia/Ho_Chi_Minh", "currentStreak": 6, "hoursRemaining": 3}}
                """.formatted(eventId, userId, HABIT, localDate);
    }

    private void send(String topic, long key, String value) throws Exception {
        template.send(topic, String.valueOf(key), value).get(20, TimeUnit.SECONDS);
    }

    private void awaitProcessed(String eventId) {
        await().atMost(Duration.ofSeconds(30)).until(() -> jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM processed_events WHERE event_id = ? AND consumer_group = 'challenge-notification'",
                Integer.class, eventId) == 1);
    }

    private int notificationsOf(long userId) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM notifications WHERE user_id = ?", Integer.class,
                userId);
    }

    private Double pointsInRedis(long userId) {
        return redis.opsForZSet().score("leaderboard:challenge:" + challenge, String.valueOf(userId));
    }

    private JsonNode boardOf(long userId) {
        return rest.exchange("/api/v1/challenges/" + challenge + "/leaderboard", HttpMethod.GET, as(userId),
                JsonNode.class).getBody().at("/data");
    }

    private List<JsonNode> listOf(long userId) {
        JsonNode body = rest.exchange("/api/v1/notifications?unreadOnly=true", HttpMethod.GET, as(userId),
                JsonNode.class).getBody();
        List<JsonNode> items = new ArrayList<>();
        body.at("/data").forEach(items::add);
        return items;
    }

    private static HttpEntity<Void> as(long userId) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(TestJwt.member(userId));
        return new HttpEntity<>(headers);
    }
}
