package com.habitarena.auth.controller;

import com.habitarena.auth.config.CorrelationIdFilter;
import com.habitarena.auth.dto.response.ApiResponse;
import com.habitarena.auth.dto.response.ReminderCandidate;
import com.habitarena.auth.service.ReminderCandidateService;
import org.slf4j.MDC;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

/** API nội bộ cho service khác, bảo vệ bằng X-Internal-Token (InternalTokenFilter) và bị Gateway chặn từ ngoài. */
@RestController
@RequestMapping("/internal/users")
public class InternalUserController {

    private final ReminderCandidateService reminderCandidateService;

    public InternalUserController(ReminderCandidateService reminderCandidateService) {
        this.reminderCandidateService = reminderCandidateService;
    }

    /** @param at thời điểm quét (UTC), ví dụ 2026-12-28T14:00:00Z */
    @GetMapping("/reminder-candidates")
    public ApiResponse<List<ReminderCandidate>> reminderCandidates(@RequestParam Instant at) {
        return ApiResponse.of(reminderCandidateService.findAt(at), MDC.get(CorrelationIdFilter.MDC_KEY));
    }
}
