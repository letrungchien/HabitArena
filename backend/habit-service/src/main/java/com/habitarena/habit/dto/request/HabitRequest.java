package com.habitarena.habit.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Body POST /habits và PUT /habits/{id} (openapi: HabitRequest). Không có userId hay status:
 * chủ sở hữu lấy từ JWT, trạng thái đổi qua PATCH /habits/{id}/status.
 */
public record HabitRequest(
        @NotBlank(message = "Vui lòng nhập tên thói quen.")
        @Size(max = 150, message = "Tên thói quen tối đa 150 ký tự.")
        String title,

        @NotNull(message = "Vui lòng chọn danh mục.")
        Long categoryId,

        @NotBlank(message = "Vui lòng nhập đơn vị.")
        @Size(max = 30, message = "Đơn vị tối đa 30 ký tự.")
        String unit,

        @NotNull(message = "Vui lòng nhập mục tiêu.")
        @Min(value = 1, message = "Mục tiêu phải lớn hơn 0.")
        Integer targetValue,

        @NotNull(message = "Vui lòng chọn lịch lặp.")
        @Valid
        ScheduleRequest schedule
) {
}
