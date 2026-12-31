package com.habitarena.challenge.event;

import java.time.LocalDate;

/** Payload v1 của topic habit.streak.at_risk.v1 do habit-service phát. */
public record StreakAtRiskReminder(Long userId, Long habitId, String habitTitle, LocalDate localDate,
                                   String timezoneIana, int currentStreak, int hoursRemaining) {

    public static final String TOPIC = "habit.streak.at_risk.v1";
}
