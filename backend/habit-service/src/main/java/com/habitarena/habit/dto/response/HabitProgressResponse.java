package com.habitarena.habit.dto.response;

import java.time.LocalDate;
import java.util.List;

/**
 * Tóm tắt tiến độ một thói quen (openapi: HabitProgress).
 *
 * @param completionRate7d số ngày đến lịch đã đạt mục tiêu / số ngày đến lịch trong 7 ngày gần nhất, gồm hôm nay
 * @param days             mỗi ngày một phần tử, cũ nhất trước
 */
public record HabitProgressResponse(Long habitId, int currentStreak, int bestStreak, double completionRate7d,
                                    double completionRate30d, long totalAchievedValue, List<DailyProgress> days) {

    /**
     * @param due           ngày có trong lịch lặp, hoặc đã có check-in theo lịch cũ
     * @param achievedValue null nếu ngày đó không check-in
     */
    public record DailyProgress(LocalDate localDate, boolean due, boolean completed, Integer achievedValue) {
    }
}
