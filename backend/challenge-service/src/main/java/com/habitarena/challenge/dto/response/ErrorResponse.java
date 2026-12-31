package com.habitarena.challenge.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * Envelope cho response lỗi: { success: false, error: { code, message, details }, meta }
 * (openapi.yaml: ErrorResponse). message là tiếng Việt để frontend hiển thị trực tiếp.
 */
public record ErrorResponse(boolean success, ErrorBody error, ApiMeta meta) {

    public static ErrorResponse of(String code, String message, List<ErrorDetail> details, String correlationId) {
        return new ErrorResponse(false, new ErrorBody(code, message, details), ApiMeta.now(correlationId));
    }

    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    public record ErrorBody(String code, String message, List<ErrorDetail> details) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ErrorDetail(String field, String message) {
    }
}
