package com.habitarena.habit.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.time.Duration;
import java.time.Instant;

/**
 * Bảng habit_sessions: phiên bấm giờ của một thói quen. Cột sinh active_lock_key do MySQL tự tính nên không map.
 * Mọi mốc thời gian truyền vào phải tròn giây như cột TIMESTAMP, nếu không MySQL làm tròn và thời lượng bị lệch.
 * Các hàm chuyển trạng thái được gọi sau khi đã kiểm tra {@link SessionStatus#canChangeTo}.
 */
@Entity
@Table(name = "habit_sessions")
public class HabitSession extends BaseEntity {

    @Column(name = "habit_id", nullable = false, updatable = false)
    private Long habitId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, columnDefinition = "VARCHAR(20)")
    private SessionStatus status = SessionStatus.RUNNING;

    @Column(name = "started_at", nullable = false, updatable = false)
    private Instant startedAt;

    @Column(name = "last_resumed_at")
    private Instant lastResumedAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    @Column(name = "accumulated_sec", nullable = false)
    private int accumulatedSec;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    protected HabitSession() {
    }

    /** Bắt đầu phiên RUNNING. */
    public HabitSession(Long habitId, Long userId, Instant now, Duration maxDuration) {
        this.habitId = habitId;
        this.userId = userId;
        this.startedAt = now;
        this.lastResumedAt = now;
        this.expiresAt = now.plus(maxDuration);
    }

    public void pause(Instant now) {
        accumulatedSec = elapsedSec(now);
        status = SessionStatus.PAUSED;
    }

    public void resume(Instant now) {
        lastResumedAt = now;
        status = SessionStatus.RUNNING;
    }

    public void finish(Instant now) {
        accumulatedSec = elapsedSec(now);
        endedAt = now;
        status = SessionStatus.COMPLETED;
    }

    /** Huỷ: đoạn đang chạy không được cộng. */
    public void cancel(Instant now) {
        endedAt = now;
        status = SessionStatus.CANCELLED;
    }

    /** Quá hạn: phiên coi như dừng tại expiresAt, đoạn đang chạy chưa được xác nhận nên không cộng. */
    public void expire() {
        endedAt = expiresAt;
        status = SessionStatus.EXPIRED;
    }

    /** Tổng giây thực tại thời điểm now, không gồm các lần tạm dừng. */
    public int elapsedSec(Instant now) {
        if (status != SessionStatus.RUNNING) {
            return accumulatedSec;
        }
        // Đồng hồ máy chủ có thể bị chỉnh lùi: không để thời lượng giảm
        return accumulatedSec + (int) Math.max(0, Duration.between(lastResumedAt, now).toSeconds());
    }

    public boolean isPastExpiry(Instant now) {
        return now.isAfter(expiresAt);
    }

    public Long getHabitId() {
        return habitId;
    }

    public Long getUserId() {
        return userId;
    }

    public SessionStatus getStatus() {
        return status;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getLastResumedAt() {
        return lastResumedAt;
    }

    public Instant getEndedAt() {
        return endedAt;
    }

    public int getAccumulatedSec() {
        return accumulatedSec;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }
}
