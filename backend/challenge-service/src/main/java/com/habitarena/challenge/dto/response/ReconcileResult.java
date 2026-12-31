package com.habitarena.challenge.dto.response;

import java.time.Instant;

/**
 * Kết quả đối soát (openapi.yaml: ReconcileResult).
 *
 * @param mismatchesFixed số thành viên có điểm thiếu, thừa hoặc sai trong Redis trước khi sửa
 */
public record ReconcileResult(Long challengeId, int membersSynced, int mismatchesFixed, Instant reconciledAtUtc) {
}
