package com.habitarena.habit.dto.response;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

/**
 * Check-in vừa ghi kèm tiến độ mới (openapi: CheckInResult).
 *
 * @param eventId mã event CheckInCompleted, dùng để đối chiếu với xp_ledger bên challenge-service
 */
public record CheckInResultResponse(@JsonUnwrapped CheckInResponse checkIn, int currentStreak, int bestStreak,
                                    double completionRate7d, String eventId) {
}
