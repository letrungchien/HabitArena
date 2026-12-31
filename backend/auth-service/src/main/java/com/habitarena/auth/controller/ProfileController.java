package com.habitarena.auth.controller;

import com.habitarena.auth.config.CorrelationIdFilter;
import com.habitarena.auth.dto.request.UpdateProfileRequest;
import com.habitarena.auth.dto.response.ApiResponse;
import com.habitarena.auth.dto.response.ProfileResponse;
import com.habitarena.auth.security.AuthenticatedUser;
import com.habitarena.auth.service.ProfileService;
import jakarta.validation.Valid;
import org.slf4j.MDC;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Nhóm API hồ sơ (openapi tag Profile). Chỉ có đường dẫn /me: hồ sơ luôn là của người đang đăng nhập,
 * không có endpoint đọc hay sửa hồ sơ theo id người khác (US-03.1 tiêu chí 2).
 */
@RestController
@RequestMapping("/api/v1/profile")
public class ProfileController {

    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping("/me")
    public ApiResponse<ProfileResponse> getMyProfile(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return ok(profileService.getMyProfile(currentUser.userId()));
    }

    @PutMapping("/me")
    public ApiResponse<ProfileResponse> updateMyProfile(@AuthenticationPrincipal AuthenticatedUser currentUser,
                                                        @Valid @RequestBody UpdateProfileRequest request) {
        return ok(profileService.updateMyProfile(currentUser.userId(), request));
    }

    private static <T> ApiResponse<T> ok(T data) {
        return ApiResponse.of(data, MDC.get(CorrelationIdFilter.MDC_KEY));
    }
}
