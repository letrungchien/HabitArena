package com.habitarena.habit.dto.response;

import com.habitarena.habit.entity.HabitStatus;

/** Thông tin tối thiểu của thói quen cho API nội bộ. */
public record HabitSummary(Long id, String title, HabitStatus status) {
}
