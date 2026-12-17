package com.habitarena.challenge.dto.response;

/**
 * Envelope cho response thành công: { success: true, data, meta } (openapi.yaml: SuccessEnvelope).
 */
public record ApiResponse<T>(boolean success, T data, ApiMeta meta) {

    public static <T> ApiResponse<T> of(T data, String correlationId) {
        return new ApiResponse<>(true, data, ApiMeta.now(correlationId));
    }
}
