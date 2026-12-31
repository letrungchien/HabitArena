package com.habitarena.challenge.dto.response;

import org.springframework.data.domain.Page;

import java.time.Instant;
import java.util.List;

/** Envelope cho danh sách có phân trang: { success: true, data: [...], meta: PageMeta } (openapi: PagedEnvelope). */
public record PagedResponse<T>(boolean success, List<T> data, PageMeta meta) {

    public static <T> PagedResponse<T> of(Page<T> page, String correlationId) {
        PageMeta meta = new PageMeta(Instant.now(), correlationId, page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
        return new PagedResponse<>(true, page.getContent(), meta);
    }
}
