package com.habitarena.habit.dto.request;

import com.habitarena.habit.entity.HabitStatus;
import jakarta.validation.constraints.NotNull;

/** Body PATCH /habits/{id}/status (openapi: ChangeHabitStatusRequest). */
public record ChangeHabitStatusRequest(
        @NotNull(message = "Vui lòng chọn trạng thái.")
        HabitStatus status
) {
}
