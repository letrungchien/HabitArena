package com.habitarena.challenge.dto.response;

import java.time.Instant;

/** meta của response phân trang (openapi: PageMeta = Meta + thông tin trang). */
public record PageMeta(Instant timestampUtc, String correlationId,
                       int page, int size, long totalElements, int totalPages) {
}
