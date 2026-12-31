package com.habitarena.challenge.dto.realtime;

import java.time.LocalDate;

public record MemberCheckedIn(long challengeId, long userId, String displayName, String habitTitle,
                              LocalDate localDate, int xpGained, int currentStreak) {
}
