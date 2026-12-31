package com.habitarena.habit.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Set;

/** Bảng ai_recommendations: đề xuất mục tiêu của AI đã qua kiểm tra. Tự nó không làm thay đổi thói quen. */
@Entity
@Table(name = "ai_recommendations")
public class AiRecommendation extends BaseEntity {

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Column(name = "habit_id", nullable = false, updatable = false)
    private Long habitId;

    @Column(name = "summary_text", nullable = false, updatable = false, columnDefinition = "TEXT")
    private String summaryText;

    @Column(name = "current_target", nullable = false, updatable = false)
    private int currentTarget;

    @Column(name = "suggested_target", nullable = false, updatable = false)
    private int suggestedTarget;

    @Column(name = "current_days_mask", nullable = false, updatable = false, columnDefinition = "TINYINT")
    private int currentDaysMask;

    @Column(name = "suggested_days_mask", nullable = false, updatable = false, columnDefinition = "TINYINT")
    private int suggestedDaysMask;

    @Column(name = "suggested_days", nullable = false, updatable = false, columnDefinition = "TINYINT")
    private int suggestedDaysPerWeek;

    @Column(length = 500, updatable = false)
    private String rationale;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30, columnDefinition = "VARCHAR(30)")
    private RecommendationStatus status = RecommendationStatus.PENDING_CONFIRMATION;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "confirmed_at")
    private Instant confirmedAt;

    protected AiRecommendation() {
    }

    /** current* là mục tiêu và lịch đã dùng để phân tích, không phải giá trị mới nhất của thói quen. */
    public AiRecommendation(Long userId, Long habitId, int currentTarget, Set<Weekday> currentDays,
                            int suggestedTarget, Set<Weekday> suggestedDays, String summaryText, String rationale,
                            Instant now) {
        this.userId = userId;
        this.habitId = habitId;
        this.currentTarget = currentTarget;
        this.currentDaysMask = Weekday.toMask(currentDays);
        this.suggestedTarget = suggestedTarget;
        this.suggestedDaysMask = Weekday.toMask(suggestedDays);
        this.suggestedDaysPerWeek = suggestedDays.size();
        this.summaryText = summaryText;
        this.rationale = rationale;
        this.createdAt = now.truncatedTo(ChronoUnit.SECONDS);
    }

    public boolean isPending() {
        return status == RecommendationStatus.PENDING_CONFIRMATION;
    }

    /** Thói quen vẫn như lúc phân tích. Khác đi thì giới hạn 50%–150% đã kiểm tra không còn đúng. */
    public boolean matches(Habit habit) {
        return habit.getTargetValue() == currentTarget
                && Weekday.toMask(habit.getSchedule().getDaysOfWeek()) == currentDaysMask;
    }

    public void accept(Instant now) {
        status = RecommendationStatus.ACCEPTED;
        confirmedAt = now.truncatedTo(ChronoUnit.SECONDS);
    }

    public void reject() {
        status = RecommendationStatus.REJECTED;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getHabitId() {
        return habitId;
    }

    public String getSummaryText() {
        return summaryText;
    }

    public int getCurrentTarget() {
        return currentTarget;
    }

    public int getSuggestedTarget() {
        return suggestedTarget;
    }

    public Set<Weekday> getCurrentDays() {
        return Weekday.fromMask(currentDaysMask);
    }

    public Set<Weekday> getSuggestedDays() {
        return Weekday.fromMask(suggestedDaysMask);
    }

    public int getSuggestedDaysPerWeek() {
        return suggestedDaysPerWeek;
    }

    public String getRationale() {
        return rationale;
    }

    public RecommendationStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getConfirmedAt() {
        return confirmedAt;
    }
}
