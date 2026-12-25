package com.habitarena.habit.dto.request;

/**
 * Body tuỳ chọn của POST /sessions/{id}/finish (openapi: FinishSessionRequest).
 * achievedValue và note chỉ dùng cho tự động check-in nên được thêm cùng API check-in (T039).
 */
public record FinishSessionRequest(boolean autoCheckIn) {
}
