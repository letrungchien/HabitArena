package com.habitarena.habit.repository;

import com.habitarena.habit.entity.HabitCheckIn;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface HabitCheckInRepository extends JpaRepository<HabitCheckIn, Long> {

    boolean existsByHabitIdAndLocalDate(Long habitId, LocalDate localDate);

    Page<HabitCheckIn> findByHabitIdAndLocalDateBetweenOrderByLocalDateDesc(
            Long habitId, LocalDate from, LocalDate to, Pageable pageable);

    List<HabitCheckIn> findByHabitIdAndLocalDateBetween(Long habitId, LocalDate from, LocalDate to);

    /** Ngày gần nhất đạt mục tiêu: mốc để biết chuỗi còn hay đã đứt. */
    @Query("SELECT MAX(c.localDate) FROM HabitCheckIn c WHERE c.habitId = :habitId AND c.completed = TRUE")
    Optional<LocalDate> findLastCompletedDate(@Param("habitId") Long habitId);

    @Query("SELECT c.localDate FROM HabitCheckIn c WHERE c.habitId = :habitId AND c.completed = TRUE "
            + "ORDER BY c.localDate DESC")
    List<LocalDate> findCompletedDatesNewestFirst(@Param("habitId") Long habitId);

    @Query("SELECT COALESCE(SUM(c.achievedValue), 0) FROM HabitCheckIn c WHERE c.habitId = :habitId")
    long sumAchievedValue(@Param("habitId") Long habitId);

    // Cho danh sách thói quen: một câu truy vấn cho cả người dùng thay vì một câu mỗi thói quen

    @Query("SELECT c.habitId FROM HabitCheckIn c WHERE c.userId = :userId AND c.localDate = :date")
    Set<Long> findHabitIdsCheckedInOn(@Param("userId") Long userId, @Param("date") LocalDate date);

    @Query("SELECT c.habitId AS habitId, MAX(c.localDate) AS localDate FROM HabitCheckIn c "
            + "WHERE c.userId = :userId AND c.completed = TRUE GROUP BY c.habitId")
    List<LastCompleted> findLastCompletedDates(@Param("userId") Long userId);

    interface LastCompleted {
        Long getHabitId();

        LocalDate getLocalDate();
    }
}
