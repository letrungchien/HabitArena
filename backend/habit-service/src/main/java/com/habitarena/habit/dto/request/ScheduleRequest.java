package com.habitarena.habit.dto.request;

import com.habitarena.habit.entity.FrequencyType;
import com.habitarena.habit.entity.Weekday;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.Set;

/** Lịch lặp trong body tạo/sửa thói quen (openapi: HabitSchedule). endDate null = không giới hạn. */
@ValidSchedule
public record ScheduleRequest(
        @NotNull(message = "Vui lòng chọn kiểu lặp.")
        FrequencyType frequencyType,

        @NotEmpty(message = "Vui lòng chọn ít nhất một ngày trong tuần.")
        Set<@NotNull(message = "Ngày trong tuần không hợp lệ.") Weekday> daysOfWeek,

        @NotNull(message = "Vui lòng chọn ngày bắt đầu.")
        LocalDate startDate,

        LocalDate endDate
) {
}
