package com.habitarena.habit.dto.response;

import com.habitarena.habit.entity.HabitCheckIn;

import java.time.Instant;
import java.time.LocalDate;

/** Một dòng trong lịch sử check-in (openapi: CheckIn). */
public record CheckInResponse(Long id, Long habitId, Long sessionId, LocalDate localDate, int achievedValue,
                              boolean completed, Instant checkedInAtUtc, String note) {

    public static CheckInResponse from(HabitCheckIn checkIn) {
        return new CheckInResponse(checkIn.getId(), checkIn.getHabitId(), checkIn.getSessionId(),
                checkIn.getLocalDate(), checkIn.getAchievedValue(), checkIn.isCompleted(),
                checkIn.getCheckedInAtUtc(), checkIn.getNote());
    }
}
