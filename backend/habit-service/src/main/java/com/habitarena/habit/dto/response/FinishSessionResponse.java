package com.habitarena.habit.dto.response;

import com.habitarena.habit.exception.ErrorCode;

/**
 * Kết quả finish (openapi: FinishSessionResult).
 *
 * @param checkIn              null nếu không yêu cầu hoặc không check-in được
 * @param checkInSkippedReason CHECKIN_ALREADY_EXISTS hoặc HABIT_NOT_DUE_TODAY; phiên vẫn COMPLETED
 */
public record FinishSessionResponse(SessionResponse session, CheckInResultResponse checkIn,
                                    ErrorCode checkInSkippedReason) {
}
