package com.habitarena.habit.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Set;

/** Bảng habit_schedules: lịch lặp, mỗi thói quen có đúng một lịch. end_date null = không giới hạn. */
@Entity
@Table(name = "habit_schedules")
public class HabitSchedule extends BaseEntity {

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "habit_id", nullable = false, unique = true, updatable = false)
    private Habit habit;

    @Enumerated(EnumType.STRING)
    @Column(name = "frequency_type", nullable = false, length = 20, columnDefinition = "VARCHAR(20)")
    private FrequencyType frequencyType;

    @Column(name = "days_of_week_mask", nullable = false, columnDefinition = "TINYINT")
    private int daysOfWeekMask;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    protected HabitSchedule() {
    }

    public HabitSchedule(FrequencyType frequencyType, Collection<Weekday> daysOfWeek,
                         LocalDate startDate, LocalDate endDate) {
        this.frequencyType = frequencyType;
        this.daysOfWeekMask = Weekday.toMask(daysOfWeek);
        this.startDate = startDate;
        this.endDate = endDate;
    }

    void attachTo(Habit habit) {
        this.habit = habit;
    }

    /** Ghi đè lịch cũ, giữ nguyên dòng trong DB (UNIQUE habit_id). */
    void copyFrom(HabitSchedule other) {
        this.frequencyType = other.frequencyType;
        this.daysOfWeekMask = other.daysOfWeekMask;
        this.startDate = other.startDate;
        this.endDate = other.endDate;
    }

    /** Lịch có rơi vào ngày này không: trong [startDate, endDate] và đúng ngày trong tuần. */
    public boolean isDueOn(LocalDate date) {
        return !date.isBefore(startDate)
                && (endDate == null || !date.isAfter(endDate))
                && (daysOfWeekMask & Weekday.of(date).bit()) != 0;
    }

    /** Có ngày đến lịch nào nằm giữa hai ngày này không, không tính hai đầu. */
    boolean hasDueDateBetween(LocalDate after, LocalDate before) {
        for (LocalDate date = after.plusDays(1); date.isBefore(before); date = date.plusDays(1)) {
            if (isDueOn(date)) {
                return true;
            }
        }
        return false;
    }

    public FrequencyType getFrequencyType() {
        return frequencyType;
    }

    public Set<Weekday> getDaysOfWeek() {
        return Weekday.fromMask(daysOfWeekMask);
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }
}
