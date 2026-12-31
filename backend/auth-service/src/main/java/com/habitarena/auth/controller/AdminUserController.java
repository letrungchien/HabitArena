package com.habitarena.auth.controller;

import com.habitarena.auth.config.CorrelationIdFilter;
import com.habitarena.auth.dto.request.ChangeRoleRequest;
import com.habitarena.auth.dto.response.AdminUser;
import com.habitarena.auth.dto.response.ApiResponse;
import com.habitarena.auth.dto.response.PagedResponse;
import com.habitarena.auth.entity.RoleName;
import com.habitarena.auth.security.AuthenticatedUser;
import com.habitarena.auth.service.AdminUserService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.slf4j.MDC;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Nhóm API quản trị người dùng (openapi tag "Admin - Users"). Chỉ SYSTEM_ADMIN:
 * URL /api/v1/admin/** đã bị chặn ở Gateway và SecurityConfig; @PreAuthorize là lớp bảo vệ cuối
 * để controller vẫn an toàn nếu ai đó đổi cấu hình URL.
 */
@RestController
@RequestMapping("/api/v1/admin/users")
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @GetMapping
    public PagedResponse<AdminUser> listUsers(
            @RequestParam(required = false) String email,
            @RequestParam(required = false) RoleName role,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "phải lớn hơn hoặc bằng 0") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "phải từ 1 đến 100")
            @Max(value = 100, message = "phải từ 1 đến 100") int size) {
        return PagedResponse.of(adminUserService.listUsers(email, role, page, size), correlationId());
    }

    @PatchMapping("/{userId}/role")
    public ApiResponse<AdminUser> changeRole(@AuthenticationPrincipal AuthenticatedUser currentUser,
                                             @PathVariable Long userId,
                                             @Valid @RequestBody ChangeRoleRequest request) {
        return ApiResponse.of(adminUserService.changeRole(currentUser.userId(), userId, request.role()),
                correlationId());
    }

    private static String correlationId() {
        return MDC.get(CorrelationIdFilter.MDC_KEY);
    }
}
