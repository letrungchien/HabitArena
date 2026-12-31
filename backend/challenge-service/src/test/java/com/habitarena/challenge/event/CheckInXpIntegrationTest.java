package com.habitarena.challenge.event;

import com.habitarena.challenge.KafkaContainerConfig;
import com.habitarena.challenge.MySqlContainerConfig;
import com.habitarena.challenge.RedisContainerConfig;
import com.habitarena.challenge.repository.XpLedgerRepository;
import com.habitarena.challenge.service.LeaderboardService;
import com.habitarena.challenge.service.XpService;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.consumer.OffsetAndMetadata;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.MessageListenerContainer;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * T048, T049, T052 (US-08.1, TC-10): event check-in đi qua Kafka, MySQL và Redis thật thành XP và điểm xếp hạng, gồm event trùng, lỗi giữa chừng
 * và consumer khởi động lại. Không có Docker thì tự bỏ qua.
 */
@SpringBootTest(properties = "spring.kafka.listener.auto-startup=true")
@Import({MySqlContainerConfig.class, KafkaContainerConfig.class, RedisContainerConfig.class})
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("it")
class CheckInXpIntegrationTest {

    private static final long HABIT = 12;
    private static final AtomicLong NEXT_USER_ID = new AtomicLong(1_000);

    @MockitoSpyBean
    private XpLedgerRepository xpLedgerRepository;
    @Autowired
    private XpService xpService;
    @Autowired
    private LeaderboardService leaderboardService;
    @Autowired
    private StringRedisTemplate redis;
    @Autowired
    private KafkaTemplate<String, String> template;
    @Autowired
    private KafkaListenerEndpointRegistry listeners;
    @Autowired
    private KafkaAdmin kafkaAdmin;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private long userId;
    /** Mỗi event mới lùi một ngày vì mỗi ngày chỉ được cộng XP một lần; gửi lại cùng event thì giữ nguyên ngày. */
    private final Map<String, LocalDate> dates = new HashMap<>();

    @BeforeEach
    void setUp() {
        userId = NEXT_USER_ID.incrementAndGet();
    }

    // ---------------------------------------------------------------- Cộng XP

    @Test
    void awardsEveryMatchingChallengeOnce() throws Exception {
        long first = joinedChallenge();
        long second = joinedChallenge();
        String eventId = send(20, 6);
        awaitProcessed(eventId);
        assertThat(jdbcTemplate.queryForList("SELECT * FROM xp_ledger WHERE event_id = ? ORDER BY challenge_id", eventId))
                .hasSize(2)
                .allSatisfy(row -> assertThat(row).containsEntry("user_id", userId).containsEntry("delta_xp", 26)
                        .containsEntry("reason", "DAILY_CHECK_IN"));
        assertThat(xpOf(first)).isEqualTo(26);
        assertThat(xpOf(second)).isEqualTo(26);
    }

    @Test
    void ignoresChallengesThatDoNotCount() throws Exception {
        List<Long> skipped = new ArrayList<>();
        skipped.add(challenge("CANCELLED", "2026-12-01", "2026-12-31"));
        skipped.add(challenge("ACTIVE", "2026-12-01", "2026-12-29"));
        skipped.add(challenge("ACTIVE", "2026-12-31", "2027-01-31"));
        skipped.forEach(id -> join(id, userId, HABIT, "ACTIVE"));
        long left = challenge("ACTIVE", "2026-12-01", "2026-12-31");
        join(left, userId, HABIT, "LEFT");
        long otherHabit = challenge("ACTIVE", "2026-12-01", "2026-12-31");
        join(otherHabit, userId, HABIT + 1, "ACTIVE");
        long otherUser = challenge("ACTIVE", "2026-12-01", "2026-12-31");
        join(otherUser, NEXT_USER_ID.incrementAndGet(), HABIT, "ACTIVE");
        // Hai đầu thời hạn đều được tính
        long oneDay = challenge("ACTIVE", "2026-12-30", "2026-12-30");
        join(oneDay, userId, HABIT, "ACTIVE");
        // Ngày check-in nằm trong thời hạn thì vẫn tính, dù theo giờ của host là chưa bắt đầu hoặc đã kết thúc
        long early = challenge("UPCOMING", "2026-12-30", "2026-12-31");
        join(early, userId, HABIT, "ACTIVE");
        long late = challenge("COMPLETED", "2026-12-01", "2026-12-30");
        join(late, userId, HABIT, "ACTIVE");

        String eventId = send(10, 0);
        awaitProcessed(eventId);
        assertThat(jdbcTemplate.queryForList("SELECT challenge_id FROM xp_ledger WHERE event_id = ?",
                Long.class, eventId)).containsExactlyInAnyOrder(oneDay, early, late);
        assertThat(xpOf(oneDay)).isEqualTo(10);
    }

    @Test
    void onlyTheFirstCheckInOfADayCounts() throws Exception {
        long both = joinedChallenge();
        String first = send(20, 1);
        String sameDay = UUID.randomUUID().toString();
        dates.put(sameDay, dates.get(first));
        send(sameDay, 30, 5);
        awaitProcessed(sameDay);
        assertThat(xpOf(both)).isEqualTo(21);
        assertThat(jdbcTemplate.queryForList("SELECT event_id FROM xp_ledger WHERE challenge_id = ?",
                String.class, both)).containsExactly(first);

        // Thử thách khác chưa có XP trong ngày đó thì vẫn được cộng
        long other = joinedChallenge();
        String third = UUID.randomUUID().toString();
        dates.put(third, dates.get(first));
        send(third, 20, 0);
        awaitProcessed(third);
        assertThat(xpOf(other)).isEqualTo(20);
        assertThat(xpOf(both)).isEqualTo(21);
    }

    // ---------------------------------------------------------------- Event trùng

    @Test
    void duplicateEventsAddXpOnce() throws Exception {
        long challenge = joinedChallenge();
        String eventId = send(20, 1);
        send(eventId, 20, 1);
        send(eventId, 20, 1);
        // Cùng người dùng nên cùng partition: event này xong thì các event trước cũng đã xong
        awaitProcessed(send(20, 2));
        assertThat(xpOf(challenge)).isEqualTo(21 + 22);
    }

    @Test
    void duplicateAndReplayedEventsAddLeaderboardPointsOnce() throws Exception {
        long challenge = joinedChallenge();
        leaderboardService.reconcile(challenge);
        String eventId = send(20, 1);
        send(eventId, 20, 1);
        awaitProcessed(send(20, 2));
        awaitLeaderboard(challenge, 21 + 22);

        MessageListenerContainer container = listeners.getListenerContainer(CheckInCompletedListener.GROUP_ID);
        container.stop();
        rewindOffsets();
        container.start();
        awaitProcessed(send(20, 3));
        awaitLeaderboard(challenge, 21 + 22 + 23);
        assertThat(xpOf(challenge)).isEqualTo(21 + 22 + 23);
        assertThat(jdbcTemplate.queryForObject("SELECT current_streak FROM challenge_participants "
                + "WHERE challenge_id = ?", Integer.class, challenge)).isEqualTo(1);
    }

    @Test
    void concurrentDeliveriesAddXpOnce() throws Exception {
        long challenge = joinedChallenge();
        String eventId = UUID.randomUUID().toString();
        ExecutorService pool = Executors.newFixedThreadPool(5);
        try {
            List<Future<?>> runs = new ArrayList<>();
            for (int i = 0; i < 5; i++) {
                runs.add(pool.submit(() -> xpService.awardCheckIn(
                        eventId, CheckInCompletedListener.GROUP_ID, payload(20, 5))));
            }
            for (Future<?> run : runs) {
                run.get(30, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }
        assertThat(xpOf(challenge)).isEqualTo(25);
    }

    @Test
    void ledgerStillBlocksDuplicateAfterProcessedEventIsCleanedUp() throws Exception {
        long challenge = joinedChallenge();
        String eventId = send(20, 1);
        awaitProcessed(eventId);
        jdbcTemplate.update("UPDATE processed_events SET processed_at = UTC_TIMESTAMP() - INTERVAL 31 DAY "
                + "WHERE event_id = ?", eventId);
        assertThat(xpService.deleteOldProcessedEvents()).isEqualTo(1);

        send(eventId, 20, 1);
        awaitProcessed(send(20, 2));
        assertThat(xpOf(challenge)).isEqualTo(21 + 22);
    }

    // ---------------------------------------------------------------- Thử lại và khởi động lại

    @Test
    void failureHalfwayRollsBackAndRetrySucceeds() throws Exception {
        long challenge = joinedChallenge();
        String eventId = UUID.randomUUID().toString();
        // Lỗi sau khi đã INSERT processed_events: nếu không rollback thì lần sau bị coi là trùng và mất XP
        doThrow(new QueryTimeoutException("database down")).doCallRealMethod()
                .when(xpLedgerRepository).addCheckInXp(eq(eventId), any(), any());
        send(eventId, 20, 3);
        awaitProcessed(eventId);
        assertThat(xpOf(challenge)).isEqualTo(23);
        verify(xpLedgerRepository, times(2)).addCheckInXp(eq(eventId), any(), any());
    }

    @Test
    void restartedConsumerCatchesUpAndReplayDoesNotAddXpAgain() throws Exception {
        long challenge = joinedChallenge();
        awaitProcessed(send(20, 1));

        MessageListenerContainer container = listeners.getListenerContainer(CheckInCompletedListener.GROUP_ID);
        container.stop();
        String whileDown = send(20, 2);
        // Như khi service chết sau khi commit DB nhưng chưa commit offset: Kafka giao lại từ đầu
        rewindOffsets();
        container.start();

        awaitProcessed(whileDown);
        awaitProcessed(send(20, 3));
        assertThat(xpOf(challenge)).isEqualTo(21 + 22 + 23);
    }

    @Test
    void invalidEventsAreSkippedWithoutBlocking() throws Exception {
        long challenge = joinedChallenge();
        sendRaw("{\"eventId\": \"no-payload\", \"eventType\": \"CheckInCompleted\"}");
        send("x".repeat(65), 20, 1);
        send(UUID.randomUUID().toString(), 0, 0);
        awaitProcessed(send(20, 1));
        assertThat(xpOf(challenge)).isEqualTo(21);
    }

    // ---------------------------------------------------------------- Hỗ trợ

    private long joinedChallenge() {
        long id = challenge("ACTIVE", "2026-12-01", "2026-12-31");
        join(id, userId, HABIT, "ACTIVE");
        return id;
    }

    private long challenge(String status, String startDate, String endDate) {
        String inviteCode = UUID.randomUUID().toString().substring(0, 32);
        jdbcTemplate.update("INSERT INTO challenges (host_user_id, title, invite_code, target_rule, start_date, "
                + "end_date, status) VALUES (1, 'Đọc sách', ?, 'Mỗi ngày', ?, ?, ?)",
                inviteCode, startDate, endDate, status);
        return jdbcTemplate.queryForObject("SELECT id FROM challenges WHERE invite_code = ?", Long.class, inviteCode);
    }

    private void join(long challengeId, long user, long habitId, String status) {
        jdbcTemplate.update("INSERT INTO challenge_participants (challenge_id, user_id, linked_habit_id, status) "
                + "VALUES (?, ?, ?, ?)", challengeId, user, habitId, status);
    }

    private int xpOf(long challengeId) {
        return jdbcTemplate.queryForObject("SELECT COALESCE(SUM(delta_xp), 0) FROM xp_ledger "
                + "WHERE challenge_id = ? AND user_id = ?", Integer.class, challengeId, userId);
    }

    private CheckInCompleted payload(int baseXp, int bonusXp) {
        return new CheckInCompleted(1L, HABIT, "Đọc sách", userId, null, LocalDate.of(2026, 12, 30), 30, true, 1,
                baseXp, bonusXp);
    }

    private String send(int baseXp, int bonusXp) throws Exception {
        String eventId = UUID.randomUUID().toString();
        send(eventId, baseXp, bonusXp);
        return eventId;
    }

    private void send(String eventId, int baseXp, int bonusXp) throws Exception {
        sendRaw("""
                {"eventId": "%s", "eventType": "CheckInCompleted", "payloadVersion": "v1",
                 "occurredAtUtc": "2026-12-30T14:10:05Z",
                 "payload": {"checkInId": 1, "habitId": %d, "habitTitle": "Đọc sách", "userId": %d,
                             "displayName": null, "localDate": "%s", "achievedValue": 30, "completed": true,
                             "currentStreak": 1, "baseXp": %d, "streakBonusXp": %d}}
                """.formatted(eventId, HABIT, userId, dateOf(eventId), baseXp, bonusXp));
    }

    private LocalDate dateOf(String eventId) {
        return dates.computeIfAbsent(eventId, id -> LocalDate.of(2026, 12, 30).minusDays(dates.size()));
    }

    private void sendRaw(String value) throws Exception {
        template.send(new ProducerRecord<>(CheckInCompleted.TOPIC, String.valueOf(userId), value))
                .get(20, TimeUnit.SECONDS);
    }

    private void awaitProcessed(String eventId) {
        await().atMost(Duration.ofSeconds(30)).until(() -> jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM processed_events WHERE event_id = ? AND consumer_group = 'challenge-xp'",
                Integer.class, eventId) == 1);
    }

    /** Redis được ghi ngay sau khi MySQL commit nên phải chờ thêm một chút. */
    private void awaitLeaderboard(long challengeId, double expected) {
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(redis.opsForZSet()
                .score("leaderboard:challenge:" + challengeId, String.valueOf(userId))).isEqualTo(expected));
    }

    private void rewindOffsets() throws Exception {
        try (AdminClient admin = AdminClient.create(kafkaAdmin.getConfigurationProperties())) {
            Map<TopicPartition, OffsetAndMetadata> committed = admin
                    .listConsumerGroupOffsets(CheckInCompletedListener.GROUP_ID)
                    .partitionsToOffsetAndMetadata().get(20, TimeUnit.SECONDS);
            assertThat(committed).isNotEmpty();
            admin.alterConsumerGroupOffsets(CheckInCompletedListener.GROUP_ID, committed.keySet().stream()
                            .collect(Collectors.toMap(partition -> partition, partition -> new OffsetAndMetadata(0))))
                    .all().get(20, TimeUnit.SECONDS);
        }
    }
}
