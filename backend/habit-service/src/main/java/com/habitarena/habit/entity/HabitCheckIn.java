package com.habitarena.habit.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

/**
 * Bảng habit_check_ins: mỗi thói quen có tối đa một check-in mỗi ngày địa phương.
 * Check-in đã ghi thì không sửa: đổi múi giờ hoặc mục tiêu về sau không làm thay đổi lịch sử.
 */
@Entity
@Table(name = "habit_check_ins")
public class HabitCheckIn extends BaseEntity {

    @Column(name = "habit_id", nullable = false, updatable = false)
    private Long habitId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Column(name = "session_id", updatable = false)
    private Long sessionId;

    @Column(name = "local_date", nullable = false, updatable = false)
    private LocalDate localDate;

    @Column(name = "achieved_value", nullable = false, updatable = false)
    private int achievedValue;

    @Column(name = "is_completed", nullable = false, updatable = false)
    private boolean completed;

    @Column(name = "checked_in_at_utc", nullable = false, updatable = false)
    private Instant checkedInAtUtc;

    @Column(length = 500, updatable = false)
    private String note;

    protected HabitCheckIn() {
    }

    /**
     * localDate được tính từ chính thời điểm check-in để hai cột luôn khớp nhau.
     *
     * @param sessionId     null nếu check-in một chạm
     * @param achievedValue null = đạt đúng mục tiêu
     */
    public HabitCheckIn(Habit habit, Long sessionId, Integer achievedValue, String note,
                        Instant now, ZoneId timezone) {
        this.habitId = habit.getId();
        this.userId = habit.getUserId();
        this.sessionId = sessionId;
        this.achievedValue = achievedValue == null ? habit.getTargetValue() : achievedValue;
        this.completed = this.achievedValue >= habit.getTargetValue();
        this.note = note;
        // Bỏ phần lẻ giây: MySQL làm tròn TIMESTAMP nên 23:59:59.7 sẽ thành 00:00:00 của ngày hôm sau
        this.checkedInAtUtc = now.truncatedTo(ChronoUnit.SECONDS);
        this.localDate = LocalDateResolver.resolve(checkedInAtUtc, timezone);
    }

    public Long getHabitId() {
        return habitId;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getSessionId() {
        return sessionId;
    }

    public LocalDate getLocalDate() {
        return localDate;
    }

    public int getAchievedValue() {
        return achievedValue;
    }

    public boolean isCompleted() {
        return completed;
    }

    public Instant getCheckedInAtUtc() {
        return checkedInAtUtc;
    }

    public String getNote() {
        return note;
    }
}
