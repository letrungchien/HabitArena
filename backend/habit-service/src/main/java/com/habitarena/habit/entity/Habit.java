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
import java.util.Set;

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

    /** Độ dài chuỗi đã đứt ngay trước chuỗi hiện tại, 0 nếu không có. */
    @Column(name = "lost_streak", nullable = false)
    private int lostStreak;

    /** Ngày cuối của khoảng bỏ lỡ nằm giữa chuỗi đã đứt và chuỗi hiện tại. */
    @Column(name = "lost_gap_end")
    private LocalDate lostGapEnd;

    /** Ngày cuối của khoảng bỏ lỡ được bỏ qua nhờ khôi phục. Khác null = thói quen đã dùng lượt duy nhất. */
    @Column(name = "streak_restored_through")
    private LocalDate streakRestoredThrough;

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

    /** Áp dụng đề xuất của AI Coach đã được người dùng xác nhận. */
    public void applySuggestion(int targetValue, Set<Weekday> daysOfWeek) {
        this.targetValue = targetValue;
        this.schedule.changeDays(daysOfWeek);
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
        if (lastCompleted == null) {
            return 0;
        }
        LocalDate keptUntil = streakRestoredThrough != null && streakRestoredThrough.isAfter(lastCompleted)
                ? streakRestoredThrough : lastCompleted;
        return schedule.hasDueDateBetween(keptUntil, today) ? 0 : currentStreak;
    }

    public boolean isStreakRestoreUsed() {
        return streakRestoredThrough != null;
    }

    /**
     * Chuỗi sẽ có nếu khôi phục ngay bây giờ, 0 nếu không khôi phục được. Đã check-in hôm nay mà chưa đạt mục tiêu
     * thì cũng là 0: ngày mai chuỗi lại đứt, khôi phục chỉ phí lượt duy nhất.
     */
    public int restorableStreakOn(LocalDate today, LocalDate lastCompleted, boolean checkedInToday) {
        if (status != HabitStatus.ACTIVE || isStreakRestoreUsed()
                || (checkedInToday && !today.equals(lastCompleted))) {
            return 0;
        }
        if (currentStreakOn(today, lastCompleted) == 0) {
            return currentStreak;
        }
        return lostStreak == 0 ? 0 : lostStreak + currentStreak;
    }

    /** Bỏ qua lần đứt chuỗi gần nhất. Gọi khi {@link #restorableStreakOn} lớn hơn 0. */
    public void restoreStreak(LocalDate today, LocalDate lastCompleted) {
        if (currentStreakOn(today, lastCompleted) == 0) {
            streakRestoredThrough = today.minusDays(1);
        } else {
            streakRestoredThrough = lostGapEnd;
            setStreak(lostStreak + currentStreak);
            lostStreak = 0;
            lostGapEnd = null;
        }
    }

    /** Cộng thêm ngày vừa đạt mục tiêu. lastCompleted là ngày đạt gần nhất trước đó, không sau date. */
    public void extendStreak(LocalDate date, LocalDate lastCompleted) {
        int kept = currentStreakOn(date, lastCompleted);
        if (kept == 0 && currentStreak > 0) {
            lostStreak = currentStreak;
            lostGapEnd = date.minusDays(1);
        }
        setStreak(kept + 1);
    }

    /** Đếm lại từ lịch sử, dùng khi check-in được chèn vào trước check-in gần nhất. */
    public void recountStreak(List<LocalDate> completedNewestFirst) {
        int streak = 0;
        int lost = 0;
        LocalDate gapEnd = null;
        LocalDate later = null;
        for (LocalDate date : completedNewestFirst) {
            if (later != null && isBrokenBetween(date, later)) {
                if (gapEnd != null) {
                    break;
                }
                gapEnd = later.minusDays(1);
            }
            if (gapEnd == null) {
                streak++;
            } else {
                lost++;
            }
            later = date;
        }
        lostStreak = lost;
        lostGapEnd = gapEnd;
        setStreak(streak);
    }

    private boolean isBrokenBetween(LocalDate date, LocalDate later) {
        boolean restored = streakRestoredThrough != null
                && !streakRestoredThrough.isBefore(date) && streakRestoredThrough.isBefore(later);
        return !restored && schedule.hasDueDateBetween(date, later);
    }

    private void setStreak(int streak) {
        currentStreak = streak;
        bestStreak = Math.max(bestStreak, streak);
    }
}
