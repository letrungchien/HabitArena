package com.habitarena.habit.dto.response;

import com.habitarena.habit.entity.FrequencyType;
import com.habitarena.habit.entity.Habit;
import com.habitarena.habit.entity.HabitSchedule;
import com.habitarena.habit.entity.HabitStatus;
import com.habitarena.habit.entity.Weekday;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;

/**
 * Thói quen trả cho client (openapi: Habit).
 *
 * @param restorableStreak chuỗi sẽ có nếu khôi phục bây giờ, 0 nếu không khôi phục được hoặc đã dùng lượt
 * @param dueToday        thói quen ACTIVE có lịch hôm nay theo múi giờ người dùng
 * @param activeSessionId id phiên RUNNING/PAUSED còn hạn, null nếu không có
 */
public record HabitResponse(
        Long id,
        String title,
        CategoryResponse category,
        String unit,
        int targetValue,
        HabitStatus status,
        int currentStreak,
        int bestStreak,
        int restorableStreak,
        ScheduleResponse schedule,
        boolean dueToday,
        boolean checkedInToday,
        Long activeSessionId,
        Instant createdAt,
        Instant updatedAt
) {

    /** @param lastCompleted ngày gần nhất đạt mục tiêu, null nếu chưa có */
    public static HabitResponse from(Habit habit, LocalDate today, Long activeSessionId,
                                     boolean checkedInToday, LocalDate lastCompleted) {
        return new HabitResponse(habit.getId(), habit.getTitle(), CategoryResponse.from(habit.getCategory()),
                habit.getUnit(), habit.getTargetValue(), habit.getStatus(),
                habit.currentStreakOn(today, lastCompleted), habit.getBestStreak(),
                habit.restorableStreakOn(today, lastCompleted, checkedInToday), ScheduleResponse.from(habit.getSchedule()),
                habit.isDueOn(today), checkedInToday, activeSessionId, habit.getCreatedAt(), habit.getUpdatedAt());
    }

    public record ScheduleResponse(FrequencyType frequencyType, Set<Weekday> daysOfWeek,
                                   LocalDate startDate, LocalDate endDate) {

        static ScheduleResponse from(HabitSchedule schedule) {
            return new ScheduleResponse(schedule.getFrequencyType(), schedule.getDaysOfWeek(),
                    schedule.getStartDate(), schedule.getEndDate());
        }
    }
}
