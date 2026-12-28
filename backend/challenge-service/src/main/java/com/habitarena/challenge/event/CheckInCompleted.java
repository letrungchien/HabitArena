package com.habitarena.challenge.event;

import java.time.LocalDate;

/**
 * Payload v1 của topic habit.checkin.completed.v1 do habit-service phát. XP đã được tính sẵn khi tạo event.
 *
 * @param displayName có thể null
 */
public record CheckInCompleted(Long checkInId, Long habitId, String habitTitle, Long userId, String displayName,
                               LocalDate localDate, int achievedValue, boolean completed, int currentStreak,
                               int baseXp, int streakBonusXp) {

    public static final String TOPIC = "habit.checkin.completed.v1";
}
