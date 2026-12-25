package com.habitarena.habit.exception;

import com.habitarena.habit.dto.response.ErrorResponse.ErrorDetail;

import java.util.List;

/**
 * Lỗi nghiệp vụ có mã lỗi rõ ràng. Service ném exception này, GlobalExceptionHandler
 * chuyển thành ErrorResponse với HTTP status tương ứng.
 */
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;
    private final transient List<ErrorDetail> details;

    public BusinessException(ErrorCode errorCode) {
        this(errorCode, errorCode.getDefaultMessage());
    }

    public BusinessException(ErrorCode errorCode, String message) {
        this(errorCode, message, List.of());
    }

    /** Kèm ngữ cảnh cho client, ví dụ activeSessionId khi SESSION_CONFLICT. */
    public BusinessException(ErrorCode errorCode, String message, List<ErrorDetail> details) {
        super(message);
        this.errorCode = errorCode;
        this.details = details;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }

    public List<ErrorDetail> getDetails() {
        return details;
    }
}
