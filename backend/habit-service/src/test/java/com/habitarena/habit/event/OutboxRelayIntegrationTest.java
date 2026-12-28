package com.habitarena.habit.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitarena.habit.KafkaContainerConfig;
import com.habitarena.habit.MySqlContainerConfig;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * T047, T049 (TC-10): gửi event từ outbox trên MySQL và Kafka thật, gồm lúc Kafka tắt và message bị từ chối.
 * Không có Docker thì tự bỏ qua.
 */
@SpringBootTest(properties = {
        "spring.kafka.admin.auto-create=true",
        "spring.kafka.producer.properties.max.request.size=100000",
        // Báo lỗi nhanh khi Kafka tắt để test không phải chờ 30 giây
        "spring.kafka.producer.properties.max.block.ms=2000",
        "spring.kafka.producer.properties.request.timeout.ms=1000",
        "spring.kafka.producer.properties.delivery.timeout.ms=2000"
})
@Import({MySqlContainerConfig.class, KafkaContainerConfig.class})
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("it")
class OutboxRelayIntegrationTest {

    @Autowired
    private OutboxRelay relay;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private KafkaContainer kafka;

    private Consumer<String, String> consumer;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("DELETE FROM outbox_events");
        consumer = new KafkaConsumer<>(Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, UUID.randomUUID().toString(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest"),
                new StringDeserializer(), new StringDeserializer());
        consumer.subscribe(List.of(EventType.CHECK_IN_COMPLETED.topic(), EventType.STREAK_AT_RISK.topic()));
    }

    @AfterEach
    void tearDown() {
        consumer.close();
    }

    @Test
    void publishesInOrderOnceWithKeyTopicAndCorrelationId() throws Exception {
        String first = insertEvent("CheckInCompleted", 101, "trace-12345678");
        String second = insertEvent("CheckInCompleted", 101, null);
        String reminder = insertEvent("StreakAtRiskReminder", 101, null);
        assertThat(relay.publishPending()).isEqualTo(3);
        assertThat(relay.publishPending()).isZero();

        List<ConsumerRecord<String, String>> records = readUntil(first, second, reminder);
        assertThat(records).extracting(ConsumerRecord::key).containsOnly("101");
        assertThat(eventIds(records, "habit.checkin.completed.v1")).containsExactly(first, second);
        assertThat(eventIds(records, "habit.streak.at_risk.v1")).containsExactly(reminder);
        ConsumerRecord<String, String> traced = records.stream()
                .filter(message -> message.value().contains(first)).findFirst().orElseThrow();
        assertThat(new String(traced.headers().lastHeader("X-Correlation-Id").value(), StandardCharsets.UTF_8))
                .isEqualTo("trace-12345678");
        for (String eventId : List.of(first, second, reminder)) {
            assertThat(row(eventId)).containsEntry("status", "PUBLISHED").containsEntry("retry_count", 0);
            assertThat(row(eventId).get("published_at")).isNotNull();
        }
    }

    @Test
    void kafkaOutageKeepsEventsUntilItRecovers() {
        String first = insertEvent("CheckInCompleted", 102, null);
        String second = insertEvent("CheckInCompleted", 102, null);
        // Đã thử nhiều hơn giới hạn: Kafka tắt lâu cũng không được chuyển sang FAILED
        jdbcTemplate.update("UPDATE outbox_events SET retry_count = 50 WHERE event_id = ?", first);
        var docker = kafka.getDockerClient();
        docker.pauseContainerCmd(kafka.getContainerId()).exec();
        try {
            assertThat(relay.publishPending()).isZero();
        } finally {
            docker.unpauseContainerCmd(kafka.getContainerId()).exec();
        }
        assertThat(row(first)).containsEntry("status", "NEW").containsEntry("retry_count", 51);
        assertThat(row(second)).containsEntry("status", "NEW").containsEntry("retry_count", 0);

        for (int i = 0; i < 10 && !"PUBLISHED".equals(row(second).get("status")); i++) {
            relay.publishPending();
        }
        assertThat(row(first)).containsEntry("status", "PUBLISHED");
        // Lần gửi lúc Kafka treo có thể vẫn tới nơi, nên event đầu được phép lặp nhưng không được mất
        assertThat(eventIds(readUntil(first, second), "habit.checkin.completed.v1")).contains(first, second);
    }

    @Test
    void rejectedEventEndsAsFailedWithoutBlockingOthers() {
        // Vượt max.request.size của producer
        String tooLarge = insertEvent("CheckInCompleted", 103, "x".repeat(200_000), null);
        String valid = insertEvent("CheckInCompleted", 103, null);
        assertThat(relay.publishPending()).isEqualTo(1);
        assertThat(row(valid)).containsEntry("status", "PUBLISHED");

        for (int retry = 1; retry <= OutboxRelay.MAX_RETRIES; retry++) {
            assertThat(row(tooLarge)).containsEntry("status", "NEW").containsEntry("retry_count", retry);
            relay.publishPending();
        }
        assertThat(row(tooLarge)).containsEntry("status", "FAILED");
    }

    @Test
    void cleanupDeletesOnlyOldPublishedEvents() {
        String oldPublished = insertEvent("CheckInCompleted", 104, null);
        String recentPublished = insertEvent("CheckInCompleted", 104, null);
        String oldFailed = insertEvent("CheckInCompleted", 104, null);
        String oldNew = insertEvent("CheckInCompleted", 104, null);
        setAge(oldPublished, "PUBLISHED", 31);
        setAge(recentPublished, "PUBLISHED", 29);
        setAge(oldFailed, "FAILED", 31);
        setAge(oldNew, "NEW", 31);
        assertThat(relay.deleteOldPublished()).isEqualTo(1);
        assertThat(jdbcTemplate.queryForList("SELECT event_id FROM outbox_events", String.class))
                .containsExactlyInAnyOrder(recentPublished, oldFailed, oldNew);
    }

    private String insertEvent(String type, long userId, String correlationId) {
        return insertEvent(type, userId, "Đọc sách", correlationId);
    }

    private String insertEvent(String type, long userId, String title, String correlationId) {
        String eventId = UUID.randomUUID().toString();
        String json = "{\"eventId\": \"%s\", \"payload\": {\"userId\": %d, \"habitTitle\": \"%s\"}}"
                .formatted(eventId, userId, title);
        jdbcTemplate.update("INSERT INTO outbox_events (event_id, aggregate_type, aggregate_id, event_type, "
                + "payload_json, correlation_id) VALUES (?, 'HABIT_CHECK_IN', 1, ?, ?, ?)",
                eventId, type, json, correlationId);
        return eventId;
    }

    private void setAge(String eventId, String status, int days) {
        jdbcTemplate.update("UPDATE outbox_events SET status = ?, created_at = UTC_TIMESTAMP() - INTERVAL ? DAY "
                + "WHERE event_id = ?", status, days, eventId);
    }

    private Map<String, Object> row(String eventId) {
        return jdbcTemplate.queryForMap("SELECT * FROM outbox_events WHERE event_id = ?", eventId);
    }

    /** Đọc tới khi thấy đủ các event; chỉ giữ message của những event này vì topic dùng chung giữa các test. */
    private List<ConsumerRecord<String, String>> readUntil(String... eventIds) {
        List<ConsumerRecord<String, String>> records = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            consumer.poll(Duration.ofSeconds(1)).forEach(message -> {
                if (List.of(eventIds).contains(eventId(message))) {
                    records.add(message);
                }
            });
            if (records.stream().map(this::eventId).distinct().count() == eventIds.length) {
                return records;
            }
        }
        throw new AssertionError("Chỉ nhận được " + records.size() + " message");
    }

    private List<String> eventIds(List<ConsumerRecord<String, String>> records, String topic) {
        return records.stream().filter(message -> message.topic().equals(topic)).map(this::eventId).toList();
    }

    private String eventId(ConsumerRecord<String, String> message) {
        try {
            return objectMapper.readTree(message.value()).get("eventId").asText();
        } catch (Exception ex) {
            throw new AssertionError(ex);
        }
    }
}
