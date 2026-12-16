package com.habitarena.challenge.dto.response;

import java.time.Instant;

/**
 * Phần meta trong mọi response (openapi.yaml: Meta).
 *
 * @param timestampUtc  thời điểm server trả response (UTC)
 * @param correlationId mã truy vết request, lấy từ header X-Correlation-Id do Gateway gắn
 */
public record ApiMeta(Instant timestampUtc, String correlationId) {

    public static ApiMeta now(String correlationId) {
        return new ApiMeta(Instant.now(), correlationId);
    }
}
