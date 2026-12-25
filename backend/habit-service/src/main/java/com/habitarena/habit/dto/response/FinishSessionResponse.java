package com.habitarena.habit.dto.response;

/** Kết quả finish (openapi: FinishSessionResult). checkIn và checkInSkippedReason được thêm ở T039. */
public record FinishSessionResponse(SessionResponse session) {
}
