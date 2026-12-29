package com.habitarena.auth.controller;

import com.habitarena.auth.config.CorrelationIdFilter;
import com.habitarena.auth.dto.response.ApiResponse;
import com.habitarena.auth.dto.response.PublicUser;
import com.habitarena.auth.dto.response.ReminderCandidate;
import com.habitarena.auth.service.ProfileService;
import com.habitarena.auth.service.ReminderCandidateService;
import jakarta.validation.constraints.Size;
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
    private final ProfileService profileService;

    public InternalUserController(ReminderCandidateService reminderCandidateService, ProfileService profileService) {
        this.reminderCandidateService = reminderCandidateService;
        this.profileService = profileService;
    }

    /** Tên hiển thị và avatar cho bảng xếp hạng, danh sách thành viên. Id không tồn tại thì bị bỏ qua. */
    @GetMapping("/summaries")
    public ApiResponse<List<PublicUser>> summaries(
            @RequestParam @Size(min = 1, max = 200, message = "phải có từ 1 đến 200 id") List<Long> ids) {
        return ApiResponse.of(profileService.getSummaries(ids), MDC.get(CorrelationIdFilter.MDC_KEY));
    }

    /** @param at thời điểm quét (UTC), ví dụ 2026-12-28T14:00:00Z */
    @GetMapping("/reminder-candidates")
    public ApiResponse<List<ReminderCandidate>> reminderCandidates(@RequestParam Instant at) {
        return ApiResponse.of(reminderCandidateService.findAt(at), MDC.get(CorrelationIdFilter.MDC_KEY));
    }
}
