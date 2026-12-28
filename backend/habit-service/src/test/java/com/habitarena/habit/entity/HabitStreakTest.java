package com.habitarena.habit.entity;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** T042 (US-06.3): luật tính chuỗi theo lịch lặp. 2026-12-21 là thứ Hai. */
class HabitStreakTest {

    private static final LocalDate MON = LocalDate.of(2026, 12, 21);

    @Test
    void consecutiveDaysExtendStreakAndMissedDayResetsIt() {
        Habit habit = habit(EnumSet.allOf(Weekday.class), null);
        habit.extendStreak(MON, null);
        habit.extendStreak(MON.plusDays(1), MON);
        assertThat(habit.currentStreakOn(MON.plusDays(2), MON.plusDays(1))).as("hôm nay chưa check-in").isEqualTo(2);
        assertThat(habit.currentStreakOn(MON.plusDays(3), MON.plusDays(1))).as("bỏ lỡ thứ Tư").isZero();

        habit.extendStreak(MON.plusDays(3), MON.plusDays(1));
        assertThat(habit.getCurrentStreak()).isEqualTo(1);
        assertThat(habit.getBestStreak()).isEqualTo(2);
    }

    @Test
    void daysOutsideScheduleDoNotBreakStreak() {
        Habit habit = habit(EnumSet.of(Weekday.MON, Weekday.WED), null);
        habit.extendStreak(MON, null);
        habit.extendStreak(MON.plusDays(2), MON);
        habit.extendStreak(MON.plusDays(7), MON.plusDays(2));
        assertThat(habit.getCurrentStreak()).isEqualTo(3);
        assertThat(habit.currentStreakOn(MON.plusDays(9), MON.plusDays(7))).isEqualTo(3);
        assertThat(habit.currentStreakOn(MON.plusDays(10), MON.plusDays(7))).isZero();
    }

    @Test
    void streakIsKeptAfterScheduleEnds() {
        Habit habit = habit(EnumSet.allOf(Weekday.class), MON);
        habit.extendStreak(MON, null);
        assertThat(habit.currentStreakOn(MON.plusDays(60), MON)).isEqualTo(1);
    }

    @Test
    void recountStopsAtFirstGap() {
        Habit habit = habit(EnumSet.allOf(Weekday.class), null);
        habit.recountStreak(List.of(MON.plusDays(5), MON.plusDays(4), MON.plusDays(3), MON));
        assertThat(habit.getCurrentStreak()).isEqualTo(3);
        assertThat(habit.getBestStreak()).isEqualTo(3);
    }

    @Test
    void noCompletedCheckInMeansZero() {
        assertThat(habit(EnumSet.allOf(Weekday.class), null).currentStreakOn(MON, null)).isZero();
    }

    @Test
    void restoreBeforeCheckingInKeepsStreakUntilNextMissedDay() {
        Habit habit = habit(EnumSet.allOf(Weekday.class), null);
        habit.extendStreak(MON, null);
        habit.extendStreak(MON.plusDays(1), MON);
        LocalDate last = MON.plusDays(1);
        assertThat(habit.restorableStreakOn(MON.plusDays(2), last, false)).as("chuỗi chưa đứt").isZero();

        LocalDate fri = MON.plusDays(4);
        assertThat(habit.restorableStreakOn(fri, last, false)).isEqualTo(2);
        habit.restoreStreak(fri, last);
        assertThat(habit.currentStreakOn(fri, last)).isEqualTo(2);
        assertThat(habit.currentStreakOn(fri.plusDays(1), last)).as("lại bỏ lỡ thứ Sáu").isZero();
        assertThat(habit.restorableStreakOn(fri.plusDays(1), last, false)).as("đã dùng lượt").isZero();

        habit.extendStreak(fri, last);
        assertThat(habit.getCurrentStreak()).isEqualTo(3);
        habit.recountStreak(List.of(fri, last, MON));
        assertThat(habit.getCurrentStreak()).as("đếm lại vẫn giữ khoảng đã khôi phục").isEqualTo(3);
    }

    @Test
    void restoreAfterCheckingInAgainJoinsBothStreaks() {
        Habit habit = habit(EnumSet.allOf(Weekday.class), null);
        habit.extendStreak(MON, null);
        habit.extendStreak(MON.plusDays(1), MON);
        LocalDate thu = MON.plusDays(3);
        habit.extendStreak(thu, MON.plusDays(1));
        habit.extendStreak(thu.plusDays(1), thu);
        assertThat(habit.restorableStreakOn(thu.plusDays(1), thu.plusDays(1), true)).isEqualTo(4);

        habit.restoreStreak(thu.plusDays(1), thu.plusDays(1));
        assertThat(habit.getCurrentStreak()).isEqualTo(4);
        assertThat(habit.getBestStreak()).isEqualTo(4);
        habit.recountStreak(List.of(thu.plusDays(1), thu, MON.plusDays(1), MON));
        assertThat(habit.getCurrentStreak()).isEqualTo(4);
    }

    @Test
    void recountRemembersLostStreak() {
        Habit habit = habit(EnumSet.allOf(Weekday.class), null);
        LocalDate last = MON.plusDays(5);
        habit.recountStreak(List.of(last, MON.plusDays(4), MON.plusDays(2), MON.plusDays(1), MON, MON.minusDays(5)));
        assertThat(habit.restorableStreakOn(last, last, true)).isEqualTo(5);
    }

    @Test
    void cannotRestoreWhenTodayIsBelowTargetOrHabitIsPaused() {
        Habit habit = habit(EnumSet.allOf(Weekday.class), null);
        habit.extendStreak(MON, null);
        LocalDate thu = MON.plusDays(3);
        assertThat(habit.restorableStreakOn(thu, MON, true)).isZero();
        assertThat(habit.restorableStreakOn(thu, MON, false)).isEqualTo(1);
        habit.changeStatus(HabitStatus.PAUSED);
        assertThat(habit.restorableStreakOn(thu, MON, false)).isZero();
        assertThat(habit(EnumSet.allOf(Weekday.class), null).restorableStreakOn(MON, null, false)).isZero();
    }

    private static Habit habit(Set<Weekday> days, LocalDate endDate) {
        return new Habit(1L, null, "Đọc sách", "phút", 30,
                new HabitSchedule(FrequencyType.CUSTOM, days, MON.minusDays(30), endDate));
    }
}
