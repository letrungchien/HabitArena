package com.habitarena.habit.controller;

import com.habitarena.habit.config.CorrelationIdFilter;
import com.habitarena.habit.dto.response.ApiResponse;
import com.habitarena.habit.dto.response.HabitSummary;
import com.habitarena.habit.service.HabitService;
import org.slf4j.MDC;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** API nội bộ cho service khác, bảo vệ bằng X-Internal-Token (InternalTokenFilter) và bị Gateway chặn từ ngoài. */
@RestController
@RequestMapping("/internal/habits")
public class InternalHabitController {

    private final HabitService habitService;

    public InternalHabitController(HabitService habitService) {
        this.habitService = habitService;
    }

    /** challenge-service hỏi trước khi gắn thói quen vào thử thách (US-07.3). */
    @GetMapping("/{habitId}")
    public ApiResponse<HabitSummary> getHabit(@PathVariable Long habitId, @RequestParam Long userId) {
        return ApiResponse.of(habitService.getSummary(habitId, userId), MDC.get(CorrelationIdFilter.MDC_KEY));
    }
}
