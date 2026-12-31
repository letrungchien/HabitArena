package com.habitarena.habit.scheduler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitarena.habit.KafkaContainerConfig;
import com.habitarena.habit.MySqlContainerConfig;
import com.habitarena.habit.client.AuthUserClient;
import com.habitarena.habit.client.AuthUserClient.ReminderCandidate;
import com.habitarena.habit.event.EventType;
import com.habitarena.habit.event.OutboxRelay;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * T060 (US-09.2, TC-13): luồng nhắc giữ chuỗi từ scheduler qua outbox tới Kafka thật. Nửa sau của luồng, từ Kafka tới
 * thông báo và WebSocket, nằm ở RealtimeIntegrationTest của challenge-service và dùng cùng mẫu message.
 * Không có Docker thì tự bỏ qua.
 */
@SpringBootTest(properties = "spring.kafka.admin.auto-create=true")
@Import({MySqlContainerConfig.class, KafkaContainerConfig.class})
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("it")
class StreakReminderKafkaIntegrationTest {

    private static final long USER = 101;

    @MockitoBean
    private Clock clock;
    @MockitoBean
    private AuthUserClient authUserClient;
    @Autowired
    private StreakReminderJob job;
    @Autowired
    private OutboxRelay relay;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private KafkaContainer kafka;

    @Test
    void sendsOneReminderPerHabitAndDayHoweverOftenTheJobRuns() throws Exception {
        when(authUserClient.findReminderCandidates(any()))
                .thenReturn(List.of(new ReminderCandidate(USER, "Asia/Ho_Chi_Minh")));
        long habit = habitCompletedOn("2026-12-27");

        // 21:00 và 21:30 ngày 28 giờ Việt Nam: chạy lặp cả trước lẫn sau khi event đã được gửi đi
        runAt("2026-12-28T14:00:00Z");
        job.remindStreaksAtRisk();
        relay.publishPending();
        runAt("2026-12-28T14:30:00Z");
        relay.publishPending();
        // Check-in ngày 28 rồi tới tối ngày 29: nhắc cho ngày mới. Cùng partition nên message này luôn tới sau cùng
        insertCheckIn(habit, "2026-12-28");
        runAt("2026-12-29T14:00:00Z");
        relay.publishPending();

        String lastEventId = "rem-101-" + habit + "-2026-12-29";
        List<ConsumerRecord<String, String>> records = readUntil(lastEventId);
        assertThat(records).hasSize(2).extracting(ConsumerRecord::key).containsOnly("101");
        assertThat(objectMapper.readTree(records.get(0).value())).isEqualTo(objectMapper.readTree("""
                {"eventId": "rem-101-%d-2026-12-28", "eventType": "StreakAtRiskReminder", "payloadVersion": "v1",
                 "occurredAtUtc": "2026-12-28T14:00:00Z",
                 "payload": {"userId": 101, "habitId": %d, "habitTitle": "Đọc sách", "localDate": "2026-12-28",
                             "timezoneIana": "Asia/Ho_Chi_Minh", "currentStreak": 6, "hoursRemaining": 3}}
                """.formatted(habit, habit)));
        assertThat(records.get(1).value()).contains(lastEventId);
    }

    private void runAt(String instant) {
        when(clock.instant()).thenReturn(Instant.parse(instant));
        job.remindStreaksAtRisk();
    }

    private long habitCompletedOn(String localDate) {
        jdbcTemplate.update("INSERT INTO habits (user_id, category_id, title, unit, target_value, current_streak, "
                + "best_streak) VALUES (?, 1, 'Đọc sách', 'phút', 30, 6, 6)", USER);
        long id = jdbcTemplate.queryForObject("SELECT MAX(id) FROM habits WHERE user_id = ?", Long.class, USER);
        jdbcTemplate.update("INSERT INTO habit_schedules (habit_id, frequency_type, days_of_week_mask, start_date) "
                + "VALUES (?, 'DAILY', 127, '2026-12-01')", id);
        insertCheckIn(id, localDate);
        return id;
    }

    private void insertCheckIn(long habitId, String localDate) {
        jdbcTemplate.update("INSERT INTO habit_check_ins (habit_id, user_id, local_date, achieved_value, is_completed) "
                + "VALUES (?, ?, ?, 30, TRUE)", habitId, USER, localDate);
    }

    /** Đọc mọi message của topic từ đầu tới khi gặp eventId. */
    private List<ConsumerRecord<String, String>> readUntil(String eventId) {
        try (Consumer<String, String> consumer = new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "reminder-test",
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest"),
                new StringDeserializer(), new StringDeserializer())) {
            consumer.subscribe(List.of(EventType.STREAK_AT_RISK.topic()));
            List<ConsumerRecord<String, String>> records = new ArrayList<>();
            for (int i = 0; i < 30; i++) {
                consumer.poll(Duration.ofSeconds(1)).forEach(records::add);
                if (records.stream().anyMatch(message -> message.value().contains(eventId))) {
                    return records;
                }
            }
            throw new AssertionError("Không thấy " + eventId + " trong " + records.size() + " message");
        }
    }
}
