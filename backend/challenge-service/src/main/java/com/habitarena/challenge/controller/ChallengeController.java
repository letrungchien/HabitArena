package com.habitarena.challenge.controller;

import com.habitarena.challenge.config.CorrelationIdFilter;
import com.habitarena.challenge.dto.request.CreateChallengeRequest;
import com.habitarena.challenge.dto.request.JoinChallengeRequest;
import com.habitarena.challenge.dto.request.UpdateChallengeRequest;
import com.habitarena.challenge.dto.request.UpdateParticipationRequest;
import com.habitarena.challenge.dto.response.ApiResponse;
import com.habitarena.challenge.dto.response.ChallengeResponse;
import com.habitarena.challenge.dto.response.PagedResponse;
import com.habitarena.challenge.dto.response.ParticipantResponse;
import com.habitarena.challenge.entity.ChallengeStatus;
import com.habitarena.challenge.entity.ParticipantStatus;
import com.habitarena.challenge.repository.ChallengeRepository.Scope;
import com.habitarena.challenge.service.ChallengeService;
import com.habitarena.challenge.service.ParticipationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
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
import java.util.Locale;

/** Nhóm API thử thách (openapi tag Challenges). Quyền host và thành viên được kiểm tra trong service. */
@RestController
@RequestMapping("/api/v1/challenges")
public class ChallengeController {

    private final ChallengeService challengeService;
    private final ParticipationService participationService;

    public ChallengeController(ChallengeService challengeService, ParticipationService participationService) {
        this.challengeService = challengeService;
        this.participationService = participationService;
    }

    /** scope: hosted (tôi tạo), joined (tôi tham gia của người khác) hoặc all. */
    @GetMapping
    public PagedResponse<ChallengeResponse> listChallenges(
            @RequestParam(defaultValue = "all")
            @Pattern(regexp = "all|hosted|joined", message = "phải là all, hosted hoặc joined") String scope,
            @RequestParam(required = false) ChallengeStatus status,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "phải từ 0 trở lên") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "phải từ 1 đến 100")
            @Max(value = 100, message = "phải từ 1 đến 100") int size) {
        return PagedResponse.of(challengeService.list(Scope.valueOf(scope.toUpperCase(Locale.ROOT)), status, page, size),
                MDC.get(CorrelationIdFilter.MDC_KEY));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ChallengeResponse> createChallenge(@Valid @RequestBody CreateChallengeRequest request) {
        return ok(challengeService.create(request));
    }

    @GetMapping("/{challengeId}")
    public ApiResponse<ChallengeResponse> getChallenge(@PathVariable Long challengeId) {
        return ok(challengeService.get(challengeId));
    }

    @PutMapping("/{challengeId}")
    public ApiResponse<ChallengeResponse> updateChallenge(@PathVariable Long challengeId,
                                                          @Valid @RequestBody UpdateChallengeRequest request) {
        return ok(challengeService.update(challengeId, request));
    }

    @PostMapping("/{challengeId}/cancel")
    public ApiResponse<ChallengeResponse> cancelChallenge(@PathVariable Long challengeId) {
        return ok(challengeService.cancel(challengeId));
    }

    @PostMapping("/{challengeId}/invite-code")
    public ApiResponse<ChallengeResponse> regenerateInviteCode(@PathVariable Long challengeId) {
        return ok(challengeService.regenerateInviteCode(challengeId));
    }

    @PostMapping("/join")
    public ApiResponse<ChallengeResponse> joinChallenge(@Valid @RequestBody JoinChallengeRequest request) {
        return ok(participationService.join(request));
    }

    @PostMapping("/{challengeId}/leave")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void leaveChallenge(@PathVariable Long challengeId) {
        participationService.leave(challengeId);
    }

    @GetMapping("/{challengeId}/participants")
    public ApiResponse<List<ParticipantResponse>> listParticipants(
            @PathVariable Long challengeId, @RequestParam(required = false) ParticipantStatus status) {
        return ok(participationService.list(challengeId, status));
    }

    /** Đổi thói quen gắn với thử thách. */
    @PatchMapping("/{challengeId}/participants/me")
    public ApiResponse<ParticipantResponse> updateMyParticipation(
            @PathVariable Long challengeId, @Valid @RequestBody UpdateParticipationRequest request) {
        return ok(participationService.changeLinkedHabit(challengeId, request.linkedHabitId()));
    }

    private static <T> ApiResponse<T> ok(T data) {
        return ApiResponse.of(data, MDC.get(CorrelationIdFilter.MDC_KEY));
    }
}
