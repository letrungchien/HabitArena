package com.habitarena.habit.exception;

/** 404 RESOURCE_NOT_FOUND, ví dụ: new ResourceNotFoundException("Không tìm thấy thói quen."). */
public class ResourceNotFoundException extends BusinessException {

    public ResourceNotFoundException(String message) {
        super(ErrorCode.RESOURCE_NOT_FOUND, message);
    }
}
