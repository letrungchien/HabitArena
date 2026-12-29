package com.habitarena.challenge.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Body POST /challenges (openapi: CreateChallengeRequest).
 *
 * @param linkedHabitId thói quen để tính XP cho chính host, có thể bỏ trống
 */
public record CreateChallengeRequest(
        @NotBlank(message = "Vui lòng nhập tên thử thách.")
        @Size(max = 150, message = "Tên thử thách tối đa 150 ký tự.")
        String title,

        @Size(max = 2000, message = "Mô tả tối đa 2000 ký tự.")
        String description,

        @NotBlank(message = "Vui lòng nhập quy tắc mục tiêu.")
        @Size(max = 255, message = "Quy tắc mục tiêu tối đa 255 ký tự.")
        String targetRule,

        @NotNull(message = "Vui lòng chọn ngày bắt đầu.")
        LocalDate startDate,

        @NotNull(message = "Vui lòng chọn ngày kết thúc.")
        LocalDate endDate,

        Long linkedHabitId
) {
}
