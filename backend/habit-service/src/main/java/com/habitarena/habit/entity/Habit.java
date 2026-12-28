package com.habitarena.habit.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.List;

/**
 * Bảng habits. user_id là tham chiếu logic tới auth_db.users.id (không có khoá ngoại xuyên database),
 * luôn lấy từ JWT. Lịch lặp đi kèm thói quen và được lưu trong cùng transaction.
 */
@Entity
@Table(name = "habits")
public class Habit extends AuditableEntity {

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(nullable = false, length = 30)
    private String unit;

    @Column(name = "target_value", nullable = false)
    private int targetValue;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, columnDefinition = "VARCHAR(20)")
    private HabitStatus status = HabitStatus.ACTIVE;

    /**
     * Chuỗi tính tới check-in đạt mục tiêu gần nhất, chỉ cập nhật trong transaction check-in. Bỏ lỡ một ngày thì
     * cột này chưa đổi, nên khi hiển thị phải dùng {@link #currentStreakOn}.
     */
    @Column(name = "current_streak", nullable = false)
    private int currentStreak;

    @Column(name = "best_streak", nullable = false)
    private int bestStreak;

    @OneToOne(mappedBy = "habit", cascade = CascadeType.ALL, orphanRemoval = true, optional = false)
    private HabitSchedule schedule;

    protected Habit() {
    }

    public Habit(Long userId, Category category, String title, String unit, int targetValue,
                 HabitSchedule schedule) {
        this.userId = userId;
        this.category = category;
        this.title = title;
        this.unit = unit;
        this.targetValue = targetValue;
        this.schedule = schedule;
        schedule.attachTo(this);
    }

    public Long getUserId() {
        return userId;
    }

    public Category getCategory() {
        return category;
    }

    public String getTitle() {
        return title;
    }

    public String getUnit() {
        return unit;
    }

    public int getTargetValue() {
        return targetValue;
    }

    public HabitStatus getStatus() {
        return status;
    }

    /** Giá trị đã lưu, có thể cũ; xem {@link #currentStreakOn}. */
    public int getCurrentStreak() {
        return currentStreak;
    }

    public int getBestStreak() {
        return bestStreak;
    }

    public HabitSchedule getSchedule() {
        return schedule;
    }

    /** Sửa thông tin và lịch lặp. Không đụng tới trạng thái, streak hay check-in đã ghi. */
    public void update(Category category, String title, String unit, int targetValue, HabitSchedule newSchedule) {
        this.category = category;
        this.title = title;
        this.unit = unit;
        this.targetValue = targetValue;
        this.schedule.copyFrom(newSchedule);
    }

    /** Gọi sau khi đã kiểm tra {@link HabitStatus#canChangeTo}. */
    public void changeStatus(HabitStatus newStatus) {
        this.status = newStatus;
    }

    /** Cần thực hiện vào ngày này: đang ACTIVE và lịch rơi vào ngày đó. */
    public boolean isDueOn(LocalDate date) {
        return status == HabitStatus.ACTIVE && schedule.isDueOn(date);
    }

    /**
     * Chuỗi hiện tại (US-06.3): về 0 khi đã bỏ lỡ một ngày đến lịch. Hôm nay chưa check-in thì chưa tính là bỏ lỡ.
     *
     * @param lastCompleted ngày gần nhất đạt mục tiêu, null nếu chưa có
     */
    public int currentStreakOn(LocalDate today, LocalDate lastCompleted) {
        return lastCompleted == null || schedule.hasDueDateBetween(lastCompleted, today) ? 0 : currentStreak;
    }

    /** Cộng thêm ngày vừa đạt mục tiêu. lastCompleted là ngày đạt gần nhất trước đó, không sau date. */
    public void extendStreak(LocalDate date, LocalDate lastCompleted) {
        setStreak(currentStreakOn(date, lastCompleted) + 1);
    }

    /** Đếm lại từ lịch sử, dùng khi check-in được chèn vào trước check-in gần nhất. */
    public void recountStreak(List<LocalDate> completedNewestFirst) {
        int streak = 0;
        LocalDate later = null;
        for (LocalDate date : completedNewestFirst) {
            if (later != null && schedule.hasDueDateBetween(date, later)) {
                break;
            }
            streak++;
            later = date;
        }
        setStreak(streak);
    }

    private void setStreak(int streak) {
        currentStreak = streak;
        bestStreak = Math.max(bestStreak, streak);
    }
}
