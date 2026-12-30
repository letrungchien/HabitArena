package com.habitarena.challenge.event;

import com.habitarena.challenge.KafkaContainerConfig;
import com.habitarena.challenge.support.MockDatabaseServices;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.time.LocalDate;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

/** T044, T045: cấu hình consumer thật trên Kafka thật, với một listener chỉ dùng trong test. */
@SpringBootTest(properties = "spring.kafka.listener.auto-startup=true")
@Import({KafkaContainerConfig.class, KafkaConsumerIntegrationTest.TestListener.class})
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("test")
@MockDatabaseServices
class KafkaConsumerIntegrationTest {

    /** Ví dụ trong API contract, thêm hai trường lạ như khi producer lên bản mới. */
    private static final String MESSAGE = """
            {
              "eventId": "%s", "eventType": "CheckInCompleted", "payloadVersion": "v1",
              "occurredAtUtc": "2026-12-30T14:10:05Z", "newField": 1,
              "payload": {
                "checkInId": 901, "habitId": 12, "habitTitle": "Đọc sách", "userId": 101,
                "displayName": "Lê Trung Chiến", "localDate": "2026-12-30", "achievedValue": 30, "completed": true,
                "currentStreak": 6, "baseXp": 20, "streakBonusXp": 6, "newField": "x"
              }
            }
            """;

    /** Listener thật cần database nên không chạy trong test này. */
    @MockitoBean
    private CheckInCompletedListener checkInCompletedListener;
    @Autowired
    private KafkaTemplate<String, String> template;
    @Autowired
    private TestListener listener;

    @Test
    void readsContractMessage() throws Exception {
        send(MESSAGE.formatted("e-1"));
        assertThat(listener.next()).isEqualTo(new EventEnvelope<>("e-1", "CheckInCompleted", "v1",
                Instant.parse("2026-12-30T14:10:05Z"), new CheckInCompleted(901L, 12L, "Đọc sách", 101L,
                "Lê Trung Chiến", LocalDate.of(2026, 12, 30), 30, true, 6, 20, 6)));
    }

    @Test
    void malformedMessageIsSkippedWithoutBlockingTheNext() throws Exception {
        send("not json");
        send(MESSAGE.formatted("e-2"));
        assertThat(listener.next().eventId()).isEqualTo("e-2");
    }

    @Test
    void failedMessageIsRetriedBeforeTheNext() throws Exception {
        listener.failOnce.set(true);
        send(MESSAGE.formatted("e-3"));
        send(MESSAGE.formatted("e-4"));
        assertThat(listener.next().eventId()).isEqualTo("e-3");
        assertThat(listener.next().eventId()).isEqualTo("e-4");
    }

    private void send(String value) throws Exception {
        template.send(CheckInCompleted.TOPIC, "101", value).get(20, TimeUnit.SECONDS);
    }

    static class TestListener {

        final AtomicBoolean failOnce = new AtomicBoolean();
        private final BlockingQueue<EventEnvelope<CheckInCompleted>> received = new LinkedBlockingQueue<>();

        @KafkaListener(topics = CheckInCompleted.TOPIC, groupId = "test")
        void onMessage(EventEnvelope<CheckInCompleted> event) {
            if (failOnce.getAndSet(false)) {
                throw new IllegalStateException("database down");
            }
            received.add(event);
        }

        EventEnvelope<CheckInCompleted> next() throws InterruptedException {
            EventEnvelope<CheckInCompleted> event = received.poll(30, TimeUnit.SECONDS);
            assertThat(event).as("message từ Kafka").isNotNull();
            return event;
        }
    }
}
