package com.habitarena.habit.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * Body tuỳ chọn của POST /sessions/{id}/finish (openapi: FinishSessionRequest).
 * achievedValue và note chỉ dùng khi autoCheckIn = true.
 *
 * @param achievedValue null = đạt đúng mục tiêu
 */
public record FinishSessionRequest(
        boolean autoCheckIn,

        @Min(value = 1, message = "Giá trị đạt được phải lớn hơn 0.")
        Integer achievedValue,

        @Size(max = 500, message = "Ghi chú tối đa 500 ký tự.")
        String note
) {

    /** Không gửi body: chỉ kết thúc phiên. */
    public static final FinishSessionRequest WITHOUT_CHECK_IN = new FinishSessionRequest(false, null, null);
}
