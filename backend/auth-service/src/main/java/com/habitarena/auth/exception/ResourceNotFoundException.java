package com.habitarena.auth.exception;

/** 404 RESOURCE_NOT_FOUND, ví dụ: new ResourceNotFoundException("Không tìm thấy người dùng."). */
public class ResourceNotFoundException extends BusinessException {

    public ResourceNotFoundException(String message) {
        super(ErrorCode.RESOURCE_NOT_FOUND, message);
    }
}
