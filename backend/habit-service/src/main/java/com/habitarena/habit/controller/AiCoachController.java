package com.habitarena.habit.controller;

import com.habitarena.habit.config.CorrelationIdFilter;
import com.habitarena.habit.dto.response.ApiResponse;
import com.habitarena.habit.dto.response.ConfirmRecommendationResponse;
import com.habitarena.habit.dto.response.PagedResponse;
import com.habitarena.habit.dto.response.RecommendationResponse;
import com.habitarena.habit.entity.RecommendationStatus;
import com.habitarena.habit.service.AiCoachService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Nhóm API AI Coach (openapi tag AI Coach). Quyền sở hữu được kiểm tra trong {@link AiCoachService}. */
@RestController
@RequestMapping("/api/v1/ai-coach")
public class AiCoachController {

    private final AiCoachService aiCoachService;

    public AiCoachController(AiCoachService aiCoachService) {
        this.aiCoachService = aiCoachService;
    }

    /** Có thể mất tới 10 giây vì phải chờ mô hình AI. */
    @PostMapping("/habits/{habitId}/analyze")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<RecommendationResponse> analyzeHabit(@PathVariable Long habitId) {
        return ApiResponse.of(aiCoachService.analyze(habitId), correlationId());
    }

    @GetMapping("/recommendations")
    public PagedResponse<RecommendationResponse> listRecommendations(
            @RequestParam(required = false) Long habitId,
            @RequestParam(required = false) RecommendationStatus status,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "phải lớn hơn hoặc bằng 0") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "phải từ 1 đến 100")
            @Max(value = 100, message = "phải từ 1 đến 100") int size) {
        return PagedResponse.of(aiCoachService.list(habitId, status, page, size), correlationId());
    }

    @PostMapping("/recommendations/{recommendationId}/confirm")
    public ApiResponse<ConfirmRecommendationResponse> confirmRecommendation(@PathVariable Long recommendationId) {
        return ApiResponse.of(aiCoachService.confirm(recommendationId), correlationId());
    }

    @PostMapping("/recommendations/{recommendationId}/reject")
    public ApiResponse<RecommendationResponse> rejectRecommendation(@PathVariable Long recommendationId) {
        return ApiResponse.of(aiCoachService.reject(recommendationId), correlationId());
    }

    private static String correlationId() {
        return MDC.get(CorrelationIdFilter.MDC_KEY);
    }
}
