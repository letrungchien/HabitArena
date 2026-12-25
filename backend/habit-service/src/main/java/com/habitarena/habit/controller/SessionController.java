package com.habitarena.habit.controller;

import com.habitarena.habit.config.CorrelationIdFilter;
import com.habitarena.habit.dto.request.FinishSessionRequest;
import com.habitarena.habit.dto.response.ApiResponse;
import com.habitarena.habit.dto.response.ErrorResponse.ErrorDetail;
import com.habitarena.habit.dto.response.FinishSessionResponse;
import com.habitarena.habit.dto.response.SessionResponse;
import com.habitarena.habit.exception.BusinessException;
import com.habitarena.habit.exception.ErrorCode;
import com.habitarena.habit.service.SessionService;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Nhóm API phiên bấm giờ (openapi tag Sessions). Quyền sở hữu được kiểm tra trong {@link SessionService}. */
@RestController
@RequestMapping("/api/v1")
public class SessionController {

    private final SessionService sessionService;

    public SessionController(SessionService sessionService) {
        this.sessionService = sessionService;
    }

    @PostMapping("/habits/{habitId}/sessions/start")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<SessionResponse> startSession(@PathVariable Long habitId) {
        return ok(sessionService.start(habitId));
    }

    /** 204 khi không có phiên đang mở. */
    @GetMapping("/habits/{habitId}/sessions/active")
    public ResponseEntity<ApiResponse<SessionResponse>> getActiveSession(@PathVariable Long habitId) {
        return sessionService.getActive(habitId)
                .map(session -> ResponseEntity.ok(ok(session)))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping("/sessions/{sessionId}/pause")
    public ApiResponse<SessionResponse> pauseSession(@PathVariable Long sessionId) {
        return ok(sessionService.pause(sessionId));
    }

    @PostMapping("/sessions/{sessionId}/resume")
    public ApiResponse<SessionResponse> resumeSession(@PathVariable Long sessionId) {
        return ok(sessionService.resume(sessionId));
    }

    @PostMapping("/sessions/{sessionId}/finish")
    public ApiResponse<FinishSessionResponse> finishSession(
            @PathVariable Long sessionId, @RequestBody(required = false) FinishSessionRequest request) {
        // Chưa có API check-in (T039): báo rõ thay vì chốt phiên mà âm thầm không check-in
        if (request != null && request.autoCheckIn()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Chưa hỗ trợ tự động check-in khi kết thúc phiên.",
                    List.of(new ErrorDetail("autoCheckIn", "chưa được hỗ trợ")));
        }
        return ok(new FinishSessionResponse(sessionService.finish(sessionId)));
    }

    @PostMapping("/sessions/{sessionId}/cancel")
    public ApiResponse<SessionResponse> cancelSession(@PathVariable Long sessionId) {
        return ok(sessionService.cancel(sessionId));
    }

    private static <T> ApiResponse<T> ok(T data) {
        return ApiResponse.of(data, MDC.get(CorrelationIdFilter.MDC_KEY));
    }
}
