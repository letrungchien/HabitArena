package com.habitarena.habit.controller;

import com.habitarena.habit.config.CorrelationIdFilter;
import com.habitarena.habit.dto.request.CheckInRequest;
import com.habitarena.habit.dto.response.ApiResponse;
import com.habitarena.habit.dto.response.CheckInResponse;
import com.habitarena.habit.dto.response.CheckInResultResponse;
import com.habitarena.habit.dto.response.ErrorResponse.ErrorDetail;
import com.habitarena.habit.dto.response.HabitProgressResponse;
import com.habitarena.habit.dto.response.PagedResponse;
import com.habitarena.habit.exception.BusinessException;
import com.habitarena.habit.exception.ErrorCode;
import com.habitarena.habit.service.CheckInService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** Nhóm API check-in và tiến độ (openapi tag Check-ins). Quyền sở hữu được kiểm tra trong {@link CheckInService}. */
@RestController
@RequestMapping("/api/v1/habits/{habitId}")
public class CheckInController {

    private static final Set<Integer> CHART_DAYS = Set.of(7, 30, 90);

    private final CheckInService checkInService;

    public CheckInController(CheckInService checkInService) {
        this.checkInService = checkInService;
    }

    /** Không gửi body = check-in một chạm, đạt đúng mục tiêu. */
    @PostMapping("/check-ins")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CheckInResultResponse> createCheckIn(
            @PathVariable Long habitId, @Valid @RequestBody(required = false) CheckInRequest request) {
        CheckInRequest body = request == null ? new CheckInRequest(null, null, null) : request;
        return ApiResponse.of(checkInService.checkIn(habitId, body), correlationId());
    }

    @GetMapping("/check-ins")
    public PagedResponse<CheckInResponse> listCheckIns(
            @PathVariable Long habitId,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "phải lớn hơn hoặc bằng 0") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "phải từ 1 đến 100")
            @Max(value = 100, message = "phải từ 1 đến 100") int size) {
        return PagedResponse.of(checkInService.history(habitId, from, to, page, size), correlationId());
    }

    @GetMapping("/progress")
    public ApiResponse<HabitProgressResponse> getHabitProgress(
            @PathVariable Long habitId, @RequestParam(defaultValue = "30") int days) {
        if (!CHART_DAYS.contains(days)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, ErrorCode.VALIDATION_ERROR.getDefaultMessage(),
                    List.of(new ErrorDetail("days", "chỉ nhận 7, 30 hoặc 90")));
        }
        return ApiResponse.of(checkInService.progress(habitId, days), correlationId());
    }

    private static String correlationId() {
        return MDC.get(CorrelationIdFilter.MDC_KEY);
    }
}
