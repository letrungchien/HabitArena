package com.habitarena.habit.dto.response;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

/**
 * Check-in vừa ghi kèm tiến độ mới (openapi: CheckInResult). eventId (không bắt buộc trong contract) được thêm
 * khi có outbox (T047).
 */
public record CheckInResultResponse(@JsonUnwrapped CheckInResponse checkIn, int currentStreak, int bestStreak,
                                    double completionRate7d) {
}
