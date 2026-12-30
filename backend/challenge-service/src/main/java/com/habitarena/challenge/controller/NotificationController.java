package com.habitarena.challenge.controller;

import com.habitarena.challenge.config.CorrelationIdFilter;
import com.habitarena.challenge.dto.response.ApiResponse;
import com.habitarena.challenge.dto.response.MarkAllReadResponse;
import com.habitarena.challenge.dto.response.NotificationResponse;
import com.habitarena.challenge.dto.response.PagedResponse;
import com.habitarena.challenge.dto.response.UnreadCountResponse;
import com.habitarena.challenge.entity.NotificationType;
import com.habitarena.challenge.service.NotificationService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.slf4j.MDC;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Trung tâm thông báo (openapi tag Notifications). Mỗi người chỉ thấy và sửa được thông báo của mình. */
@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public PagedResponse<NotificationResponse> listNotifications(
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(required = false) NotificationType type,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "phải từ 0 trở lên") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "phải từ 1 đến 100")
            @Max(value = 100, message = "phải từ 1 đến 100") int size) {
        return PagedResponse.of(notificationService.list(unreadOnly, type, page, size),
                MDC.get(CorrelationIdFilter.MDC_KEY));
    }

    @GetMapping("/unread-count")
    public ApiResponse<UnreadCountResponse> getUnreadCount() {
        return ok(new UnreadCountResponse(notificationService.countUnread()));
    }

    @PatchMapping("/{notificationId}/read")
    public ApiResponse<NotificationResponse> markRead(@PathVariable Long notificationId) {
        return ok(notificationService.markRead(notificationId));
    }

    @PatchMapping("/read-all")
    public ApiResponse<MarkAllReadResponse> markAllRead() {
        return ok(new MarkAllReadResponse(notificationService.markAllRead()));
    }

    private static <T> ApiResponse<T> ok(T data) {
        return ApiResponse.of(data, MDC.get(CorrelationIdFilter.MDC_KEY));
    }
}
