package com.habitarena.habit.client;

/**
 * Toàn bộ dữ liệu gửi cho mô hình AI (ADR-0005): chỉ số liệu tổng hợp 7 ngày của một thói quen. Không thêm tên, email,
 * id, tiêu đề thói quen hay ghi chú vào đây.
 *
 * @param dueDays               số ngày đến lịch, không tính hôm nay nếu chưa check-in
 * @param averageAchievedValue  trung bình mỗi lần check-in, null nếu chưa check-in lần nào
 * @param averageSessionMinutes trung bình mỗi phiên bấm giờ đã hoàn thành, null nếu không có phiên
 * @param minTarget             mục tiêu nhỏ nhất được chấp nhận (50% mục tiêu hiện tại)
 * @param maxTarget             mục tiêu lớn nhất được chấp nhận (150% mục tiêu hiện tại)
 */
public record CoachStats(String unit, int currentTarget, int currentDaysPerWeek, int dueDays, int completedDays,
                         Double averageAchievedValue, Double averageSessionMinutes, int currentStreak,
                         int minTarget, int maxTarget) {
}
