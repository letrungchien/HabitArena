package com.habitarena.challenge.controller;

import com.habitarena.challenge.config.CorrelationIdFilter;
import com.habitarena.challenge.dto.response.ApiResponse;
import com.habitarena.challenge.dto.response.LeaderboardResponse;
import com.habitarena.challenge.dto.response.ReconcileResult;
import com.habitarena.challenge.service.LeaderboardService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.slf4j.MDC;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Bảng xếp hạng thử thách (openapi tag Leaderboard). Quyền xem được kiểm tra trong {@link LeaderboardService}. */
@RestController
@RequestMapping("/api/v1")
public class LeaderboardController {

    private final LeaderboardService leaderboardService;

    public LeaderboardController(LeaderboardService leaderboardService) {
        this.leaderboardService = leaderboardService;
    }

    @GetMapping("/challenges/{challengeId}/leaderboard")
    public ApiResponse<LeaderboardResponse> getLeaderboard(
            @PathVariable Long challengeId,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "phải từ 1 đến 100")
            @Max(value = 100, message = "phải từ 1 đến 100") int limit) {
        return ok(leaderboardService.getLeaderboard(challengeId, limit));
    }

    /** URL /admin/** đã bị chặn ở Gateway và SecurityConfig; @PreAuthorize là lớp bảo vệ cuối. */
    @PostMapping("/admin/challenges/{challengeId}/leaderboard/reconcile")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ApiResponse<ReconcileResult> reconcile(@PathVariable Long challengeId) {
        return ok(leaderboardService.reconcile(challengeId));
    }

    private static <T> ApiResponse<T> ok(T data) {
        return ApiResponse.of(data, MDC.get(CorrelationIdFilter.MDC_KEY));
    }
}
