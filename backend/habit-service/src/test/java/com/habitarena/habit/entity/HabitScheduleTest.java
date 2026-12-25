package com.habitarena.habit.entity;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class HabitScheduleTest {

    /** Thứ Hai. */
    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 21);

    @Test
    void weekdayBitsMatchErd() {
        assertThat(List.of(Weekday.values())).extracting(Weekday::bit).containsExactly(1, 2, 4, 8, 16, 32, 64);
        assertThat(Weekday.toMask(EnumSet.allOf(Weekday.class))).isEqualTo(127);
        assertThat(Weekday.toMask(List.of(Weekday.MON, Weekday.WED, Weekday.SUN))).isEqualTo(69);
        assertThat(Weekday.fromMask(69)).containsExactly(Weekday.MON, Weekday.WED, Weekday.SUN);
        assertThat(Weekday.of(MONDAY)).isEqualTo(Weekday.MON);
        assertThat(Weekday.of(MONDAY.plusDays(6))).isEqualTo(Weekday.SUN);
    }

    @Test
    void dueOnlyOnSelectedDaysWithinInclusiveDateRange() {
        var schedule = new HabitSchedule(FrequencyType.CUSTOM, List.of(Weekday.MON), MONDAY, MONDAY.plusDays(7));

        assertThat(schedule.isDueOn(MONDAY.minusDays(7))).as("trước startDate").isFalse();
        assertThat(schedule.isDueOn(MONDAY)).as("đúng startDate").isTrue();
        assertThat(schedule.isDueOn(MONDAY.plusDays(1))).as("thứ Ba").isFalse();
        assertThat(schedule.isDueOn(MONDAY.plusDays(7))).as("đúng endDate").isTrue();
        assertThat(schedule.isDueOn(MONDAY.plusDays(14))).as("sau endDate").isFalse();
    }

    @Test
    void noEndDateMeansUnlimited() {
        var schedule = new HabitSchedule(FrequencyType.DAILY, EnumSet.allOf(Weekday.class), MONDAY, null);
        assertThat(schedule.isDueOn(MONDAY.plusYears(5))).isTrue();
    }

    @ParameterizedTest(name = "{0} → {1}: {2}")
    @CsvSource({
            "ACTIVE, PAUSED, true", "ACTIVE, ARCHIVED, true", "ACTIVE, ACTIVE, false",
            "PAUSED, ACTIVE, true", "PAUSED, ARCHIVED, true", "PAUSED, PAUSED, false",
            "ARCHIVED, ACTIVE, false", "ARCHIVED, PAUSED, false", "ARCHIVED, ARCHIVED, false",
    })
    void statusTransitions(HabitStatus from, HabitStatus to, boolean allowed) {
        assertThat(from.canChangeTo(to)).isEqualTo(allowed);
    }
}
