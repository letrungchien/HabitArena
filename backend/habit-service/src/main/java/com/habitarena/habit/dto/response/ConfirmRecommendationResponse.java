package com.habitarena.habit.dto.response;

/** Đề xuất vừa áp dụng cùng thói quen sau khi cập nhật (openapi: ConfirmRecommendationResponse). */
public record ConfirmRecommendationResponse(RecommendationResponse recommendation, HabitResponse habit) {
}
