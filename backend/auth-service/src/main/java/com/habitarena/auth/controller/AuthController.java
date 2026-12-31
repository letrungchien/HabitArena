package com.habitarena.auth.controller;

import com.habitarena.auth.config.CorrelationIdFilter;
import com.habitarena.auth.dto.request.LoginRequest;
import com.habitarena.auth.dto.request.RefreshTokenRequest;
import com.habitarena.auth.dto.request.RegisterRequest;
import com.habitarena.auth.dto.response.ApiResponse;
import com.habitarena.auth.dto.response.AuthTokensResponse;
import com.habitarena.auth.security.AuthenticatedUser;
import com.habitarena.auth.service.AuthService;
import jakarta.validation.Valid;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Nhóm API xác thực theo openapi.yaml (tag Auth). Gateway định tuyến /api/v1/auth/** về đây. */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthTokensResponse>> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ok(authService.register(request)));
    }

    @PostMapping("/login")
    public ApiResponse<AuthTokensResponse> login(@Valid @RequestBody LoginRequest request) {
        return ok(authService.login(request));
    }

    @PostMapping("/refresh")
    public ApiResponse<AuthTokensResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return ok(authService.refresh(request.refreshToken()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@AuthenticationPrincipal AuthenticatedUser currentUser,
                                       @Valid @RequestBody RefreshTokenRequest request) {
        authService.logout(currentUser.userId(), request.refreshToken());
        return ResponseEntity.noContent().build();
    }

    private static <T> ApiResponse<T> ok(T data) {
        return ApiResponse.of(data, MDC.get(CorrelationIdFilter.MDC_KEY));
    }
}
