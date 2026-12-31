package com.habitarena.habit.event;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitarena.habit.entity.FrequencyType;
import com.habitarena.habit.entity.Habit;
import com.habitarena.habit.entity.HabitCheckIn;
import com.habitarena.habit.entity.HabitSchedule;
import com.habitarena.habit.entity.Weekday;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumSet;

import static com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS;
import static org.assertj.core.api.Assertions.assertThat;

/** T045: JSON phải khớp ví dụ trong API contract (phần II mục 2.2), và quy tắc XP của v1. */
class CheckInCompletedTest {

    private static final Instant NOW = Instant.parse("2026-12-30T14:10:05Z");

    private final ObjectMapper objectMapper = Jackson2ObjectMapperBuilder.json()
            .featuresToDisable(WRITE_DATES_AS_TIMESTAMPS).build();

    @Test
    void matchesContractExample() throws Exception {
        var event = EventEnvelope.of(EventType.CHECK_IN_COMPLETED, "7c1e2a90-4b3f-4e11-9c2a-1a2b3c4d5e6f", NOW,
                CheckInCompleted.of(habit(), checkIn(30), "Lê Trung Chiến", 6));
        assertThat(objectMapper.readTree(objectMapper.writeValueAsString(event))).isEqualTo(objectMapper.readTree("""
                {
                  "eventId": "7c1e2a90-4b3f-4e11-9c2a-1a2b3c4d5e6f",
                  "eventType": "CheckInCompleted",
                  "payloadVersion": "v1",
                  "occurredAtUtc": "2026-12-30T14:10:05Z",
                  "payload": {
                    "checkInId": 901,
                    "habitId": 12,
                    "habitTitle": "Đọc sách",
                    "userId": 101,
                    "displayName": "Lê Trung Chiến",
                    "localDate": "2026-12-30",
                    "achievedValue": 30,
                    "completed": true,
                    "currentStreak": 6,
                    "baseXp": 20,
                    "streakBonusXp": 6
                  }
                }
                """));
    }

    @ParameterizedTest
    @CsvSource({"30, 1, 20, 1", "30, 10, 20, 10", "30, 11, 20, 10", "29, 0, 10, 0", "29, 4, 10, 4"})
    void xpDependsOnTargetAndStreak(int achieved, int streak, int baseXp, int bonusXp) {
        CheckInCompleted payload = CheckInCompleted.of(habit(), checkIn(achieved), null, streak);
        assertThat(payload.baseXp()).isEqualTo(baseXp);
        assertThat(payload.streakBonusXp()).isEqualTo(bonusXp);
    }

    private static HabitCheckIn checkIn(int achieved) {
        HabitCheckIn checkIn = new HabitCheckIn(habit(), null, achieved, null, NOW, ZoneId.of("Asia/Ho_Chi_Minh"));
        ReflectionTestUtils.setField(checkIn, "id", 901L);
        return checkIn;
    }

    private static Habit habit() {
        Habit habit = new Habit(101L, null, "Đọc sách", "phút", 30, new HabitSchedule(FrequencyType.DAILY,
                EnumSet.allOf(Weekday.class), LocalDate.of(2026, 12, 1), null));
        ReflectionTestUtils.setField(habit, "id", 12L);
        return habit;
    }
}
