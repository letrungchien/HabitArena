package com.habitarena.challenge.exception;

/**
 * Lỗi nghiệp vụ có mã lỗi rõ ràng. Service ném exception này, GlobalExceptionHandler
 * chuyển thành ErrorResponse với HTTP status tương ứng.
 */
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    public BusinessException(ErrorCode errorCode) {
        this(errorCode, errorCode.getDefaultMessage());
    }

    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
