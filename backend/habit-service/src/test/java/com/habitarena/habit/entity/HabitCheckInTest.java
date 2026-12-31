package com.habitarena.habit.entity;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** T038: giá trị mặc định, đạt mục tiêu hay chưa, và ngày địa phương khớp với thời điểm check-in. */
class HabitCheckInTest {

    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final Instant NOW = Instant.parse("2026-12-28T02:00:00Z");

    private final Habit habit = new Habit(101L, null, "Đọc sách", "phút", 30,
            new HabitSchedule(FrequencyType.DAILY, List.of(Weekday.values()), LocalDate.of(2026, 12, 21), null));

    @Test
    void oneTapCheckInUsesTargetValue() {
        HabitCheckIn checkIn = new HabitCheckIn(habit, null, null, null, NOW, VIETNAM);
        assertThat(checkIn.getAchievedValue()).isEqualTo(30);
        assertThat(checkIn.isCompleted()).isTrue();
        assertThat(checkIn.getUserId()).isEqualTo(101L);
        assertThat(checkIn.getSessionId()).isNull();
    }

    @Test
    void isCompletedOnlyWhenTargetIsReached() {
        assertThat(new HabitCheckIn(habit, null, 29, null, NOW, VIETNAM).isCompleted()).isFalse();
        assertThat(new HabitCheckIn(habit, null, 30, null, NOW, VIETNAM).isCompleted()).isTrue();
        assertThat(new HabitCheckIn(habit, null, 45, null, NOW, VIETNAM).isCompleted()).isTrue();
    }

    @Test
    void lastFractionOfTheDayStaysOnThatDay() {
        HabitCheckIn checkIn = new HabitCheckIn(habit, null, null, null,
                Instant.parse("2026-12-28T16:59:59.700Z"), VIETNAM);
        assertThat(checkIn.getCheckedInAtUtc()).isEqualTo(Instant.parse("2026-12-28T16:59:59Z"));
        assertThat(checkIn.getLocalDate()).isEqualTo("2026-12-28");
    }
}
