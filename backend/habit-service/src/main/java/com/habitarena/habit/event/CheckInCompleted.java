package com.habitarena.habit.event;

import com.habitarena.habit.entity.Habit;
import com.habitarena.habit.entity.HabitCheckIn;

import java.time.LocalDate;

/**
 * Payload v1 của topic habit.checkin.completed.v1. XP được chốt tại lúc check-in nên consumer chỉ việc cộng,
 * không tính lại.
 */
public record CheckInCompleted(Long checkInId, Long habitId, String habitTitle, Long userId, String displayName,
                               LocalDate localDate, int achievedValue, boolean completed, int currentStreak,
                               int baseXp, int streakBonusXp) {

    private static final int COMPLETED_XP = 20;
    private static final int PARTIAL_XP = 10;
    private static final int MAX_STREAK_BONUS_XP = 10;

    /** @param currentStreak chuỗi sau khi đã tính check-in này */
    public static CheckInCompleted of(Habit habit, HabitCheckIn checkIn, String displayName, int currentStreak) {
        return new CheckInCompleted(checkIn.getId(), checkIn.getHabitId(), habit.getTitle(), checkIn.getUserId(),
                displayName, checkIn.getLocalDate(), checkIn.getAchievedValue(), checkIn.isCompleted(), currentStreak,
                checkIn.isCompleted() ? COMPLETED_XP : PARTIAL_XP, Math.min(currentStreak, MAX_STREAK_BONUS_XP));
    }
}
