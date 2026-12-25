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

    /** Giá trị dẫn xuất, chỉ cập nhật trong transaction check-in (T039). */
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
}
