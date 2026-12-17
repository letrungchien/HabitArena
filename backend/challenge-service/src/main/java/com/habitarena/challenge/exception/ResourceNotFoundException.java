package com.habitarena.challenge.exception;

/** 404 RESOURCE_NOT_FOUND, ví dụ: new ResourceNotFoundException("Không tìm thấy thử thách."). */
public class ResourceNotFoundException extends BusinessException {

    public ResourceNotFoundException(String message) {
        super(ErrorCode.RESOURCE_NOT_FOUND, message);
    }
}
