package com.habitarena.challenge.exception;

import org.springframework.http.HttpStatus;

/**
 * Mã lỗi challenge-service dùng, khớp enum ErrorCode trong openapi.yaml.
 * Mỗi mã gắn sẵn HTTP status và thông điệp tiếng Việt mặc định.
 */
public enum ErrorCode {

    VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "Dữ liệu không hợp lệ."),
    INVALID_LINKED_HABIT(HttpStatus.BAD_REQUEST, "Thói quen gắn kèm không hợp lệ."),

    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "Bạn cần đăng nhập để tiếp tục."),
    TOKEN_EXPIRED(HttpStatus.UNAUTHORIZED, "Phiên đăng nhập đã hết hạn."),

    FORBIDDEN(HttpStatus.FORBIDDEN, "Bạn không có quyền thực hiện thao tác này."),
    NOT_RESOURCE_OWNER(HttpStatus.FORBIDDEN, "Bạn không có quyền thao tác trên tài nguyên này."),
    // Không có HOST_ROLE_REQUIRED: mọi MEMBER tạo được thử thách; sửa/hủy/đổi mã mời của người
    // không phải host thử thách trả NOT_RESOURCE_OWNER.
    NOT_CHALLENGE_MEMBER(HttpStatus.FORBIDDEN, "Bạn chưa tham gia thử thách này."),

    RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "Không tìm thấy dữ liệu."),
    INVITE_CODE_NOT_FOUND(HttpStatus.NOT_FOUND, "Mã mời không tồn tại."),

    ALREADY_JOINED_CHALLENGE(HttpStatus.CONFLICT, "Bạn đã tham gia thử thách này."),
    CHALLENGE_CLOSED(HttpStatus.CONFLICT, "Thử thách đã kết thúc hoặc bị hủy."),
    HOST_CANNOT_LEAVE(HttpStatus.CONFLICT, "Chủ thử thách không thể rời thử thách."),
    ACTIVE_CHALLENGE_LIMIT_REACHED(HttpStatus.CONFLICT,
            "Bạn đang có 3 thử thách chưa kết thúc. Hãy chờ một thử thách kết thúc hoặc hủy bớt rồi tạo mới."),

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
