package com.habitarena.habit.controller;

import com.habitarena.habit.config.CorrelationIdFilter;
import com.habitarena.habit.dto.request.ChangeHabitStatusRequest;
import com.habitarena.habit.dto.request.HabitRequest;
import com.habitarena.habit.dto.response.ApiResponse;
import com.habitarena.habit.dto.response.HabitResponse;
import com.habitarena.habit.entity.HabitStatus;
import com.habitarena.habit.service.HabitService;
import jakarta.validation.Valid;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Nhóm API thói quen (openapi tag Habits). Quyền sở hữu được kiểm tra trong {@link HabitService}. */
@RestController
@RequestMapping("/api/v1/habits")
public class HabitController {

    private final HabitService habitService;

    public HabitController(HabitService habitService) {
        this.habitService = habitService;
    }

    /** status có thể lặp lại (status=ACTIVE&status=PAUSED); bỏ trống thì ẩn ARCHIVED. */
    @GetMapping
    public ApiResponse<List<HabitResponse>> listHabits(
            @RequestParam(required = false) List<HabitStatus> status,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(defaultValue = "false") boolean todayOnly) {
        return ok(habitService.list(status, categoryId, todayOnly));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<HabitResponse> createHabit(@Valid @RequestBody HabitRequest request) {
        return ok(habitService.create(request));
    }

    @GetMapping("/{habitId}")
    public ApiResponse<HabitResponse> getHabit(@PathVariable Long habitId) {
        return ok(habitService.get(habitId));
    }

    @PutMapping("/{habitId}")
    public ApiResponse<HabitResponse> updateHabit(@PathVariable Long habitId,
                                                  @Valid @RequestBody HabitRequest request) {
        return ok(habitService.update(habitId, request));
    }

    @PatchMapping("/{habitId}/status")
    public ApiResponse<HabitResponse> changeHabitStatus(@PathVariable Long habitId,
                                                        @Valid @RequestBody ChangeHabitStatusRequest request) {
        return ok(habitService.changeStatus(habitId, request.status()));
    }

    /** Khôi phục chuỗi đã đứt, mỗi thói quen đúng một lần. */
    @PostMapping("/{habitId}/streak/restore")
    public ApiResponse<HabitResponse> restoreStreak(@PathVariable Long habitId) {
        return ok(habitService.restoreStreak(habitId));
    }

    private static <T> ApiResponse<T> ok(T data) {
        return ApiResponse.of(data, MDC.get(CorrelationIdFilter.MDC_KEY));
    }
}
