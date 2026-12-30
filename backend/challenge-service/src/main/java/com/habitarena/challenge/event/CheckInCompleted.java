package com.habitarena.challenge.event;

import java.time.LocalDate;

/**
 * Payload v1 của topic habit.checkin.completed.v1 do habit-service phát. XP đã được tính sẵn khi tạo event.
 *
 * @param displayName habit-service để null, listener điền tên lấy từ auth-service
 */
public record CheckInCompleted(Long checkInId, Long habitId, String habitTitle, Long userId, String displayName,
                               LocalDate localDate, int achievedValue, boolean completed, int currentStreak,
                               int baseXp, int streakBonusXp) {

    public static final String TOPIC = "habit.checkin.completed.v1";

    CheckInCompleted withDisplayName(String name) {
        return new CheckInCompleted(checkInId, habitId, habitTitle, userId, name, localDate, achievedValue, completed,
                currentStreak, baseXp, streakBonusXp);
    }
}
