package com.habitarena.habit.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * Body tuỳ chọn của POST /habits/{id}/check-ins (openapi: CheckInRequest). Không có ngày: server tự tính.
 *
 * @param achievedValue null = đạt đúng mục tiêu (check-in một chạm)
 * @param sessionId     phiên đã hoàn thành của chính thói quen này, null nếu không bấm giờ
 */
public record CheckInRequest(
        @Min(value = 1, message = "Giá trị đạt được phải lớn hơn 0.")
        Integer achievedValue,

        Long sessionId,

        @Size(max = 500, message = "Ghi chú tối đa 500 ký tự.")
        String note
) {
}
