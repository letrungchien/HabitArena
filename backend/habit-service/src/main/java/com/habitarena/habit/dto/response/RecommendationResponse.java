package com.habitarena.habit.dto.response;

import com.habitarena.habit.entity.AiRecommendation;
import com.habitarena.habit.entity.RecommendationStatus;
import com.habitarena.habit.entity.Weekday;

import java.time.Instant;
import java.util.Set;

/**
 * Đề xuất mục tiêu của AI (openapi: Recommendation). Có thêm currentDays, suggestedDays so với openapi để người dùng
 * thấy đúng những ngày sẽ áp dụng trước khi xác nhận.
 *
 * @param confirmedAt null nếu chưa xác nhận hoặc đã từ chối
 */
public record RecommendationResponse(Long id, Long habitId, RecommendationStatus status, String summaryText,
                                     int currentTarget, int suggestedTarget, Set<Weekday> currentDays,
                                     Set<Weekday> suggestedDays, int suggestedDaysPerWeek, String rationale,
                                     Instant createdAt, Instant confirmedAt) {

    public static RecommendationResponse from(AiRecommendation r) {
        return new RecommendationResponse(r.getId(), r.getHabitId(), r.getStatus(), r.getSummaryText(),
                r.getCurrentTarget(), r.getSuggestedTarget(), r.getCurrentDays(), r.getSuggestedDays(),
                r.getSuggestedDaysPerWeek(), r.getRationale(), r.getCreatedAt(), r.getConfirmedAt());
    }
}
