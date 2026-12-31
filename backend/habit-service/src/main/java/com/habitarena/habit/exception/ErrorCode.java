package com.habitarena.habit.exception;

import org.springframework.http.HttpStatus;

/**
 * Mã lỗi habit-service dùng, khớp enum ErrorCode trong openapi.yaml.
 * Mỗi mã gắn sẵn HTTP status và thông điệp tiếng Việt mặc định.
 */
public enum ErrorCode {

    VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "Dữ liệu không hợp lệ."),
    INVALID_STATE_TRANSITION(HttpStatus.BAD_REQUEST, "Không thể chuyển trạng thái này."),
    CATEGORY_NOT_AVAILABLE(HttpStatus.BAD_REQUEST, "Danh mục không khả dụng."),
    HABIT_NOT_DUE_TODAY(HttpStatus.BAD_REQUEST, "Hôm nay không phải ngày thực hiện thói quen này."),
    INSUFFICIENT_HISTORY(HttpStatus.BAD_REQUEST, "Cần ít nhất 3 ngày đến lịch trong 7 ngày qua để AI phân tích."),

    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "Bạn cần đăng nhập để tiếp tục."),
    TOKEN_EXPIRED(HttpStatus.UNAUTHORIZED, "Phiên đăng nhập đã hết hạn."),

    FORBIDDEN(HttpStatus.FORBIDDEN, "Bạn không có quyền thực hiện thao tác này."),
    NOT_RESOURCE_OWNER(HttpStatus.FORBIDDEN, "Bạn không có quyền thao tác trên tài nguyên này."),

    RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "Không tìm thấy dữ liệu."),

    CATEGORY_ALREADY_EXISTS(HttpStatus.CONFLICT, "Danh mục đã tồn tại."),
    HABIT_ARCHIVED(HttpStatus.CONFLICT, "Thói quen đã được lưu trữ."),
    HABIT_NOT_ACTIVE(HttpStatus.CONFLICT, "Thói quen đang không hoạt động."),
    SESSION_CONFLICT(HttpStatus.CONFLICT, "Thói quen này đang có một phiên chưa kết thúc."),
    SESSION_EXPIRED(HttpStatus.CONFLICT, "Phiên đã quá hạn."),
    CHECKIN_ALREADY_EXISTS(HttpStatus.CONFLICT, "Bạn đã check-in thói quen này hôm nay."),
    STREAK_RESTORE_USED(HttpStatus.CONFLICT, "Bạn đã dùng lượt khôi phục chuỗi của thói quen này."),
    STREAK_NOT_RESTORABLE(HttpStatus.CONFLICT, "Không có chuỗi nào để khôi phục lúc này."),
    RECOMMENDATION_ALREADY_RESOLVED(HttpStatus.CONFLICT, "Đề xuất này đã được xử lý."),

    RECOMMENDATION_OUTDATED(HttpStatus.CONFLICT, "Thói quen đã thay đổi hoặc đã có đề xuất mới hơn. Hãy phân tích lại."),
    STREAK_WOULD_BREAK(HttpStatus.CONFLICT,
            "Áp dụng lúc này sẽ làm đứt chuỗi vì lịch có thêm ngày. Hãy xác nhận sau lần check-in kế tiếp."),

    AI_DAILY_LIMIT_REACHED(HttpStatus.TOO_MANY_REQUESTS, "Bạn đã dùng hết lượt phân tích hôm nay."),
    AI_RESPONSE_INVALID(HttpStatus.UNPROCESSABLE_ENTITY, "AI trả lời không hợp lệ nên đề xuất đã bị bỏ. Hãy thử lại."),
    AI_PROVIDER_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "AI tạm thời không phản hồi. Hãy thử lại sau ít phút."),
    SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "Dịch vụ tạm thời không khả dụng."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Đã có lỗi xảy ra, vui lòng thử lại sau.");

    private final HttpStatus status;
    private final String defaultMessage;

    ErrorCode(HttpStatus status, String defaultMessage) {
        this.status = status;
        this.defaultMessage = defaultMessage;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getDefaultMessage() {
        return defaultMessage;
    }
}
