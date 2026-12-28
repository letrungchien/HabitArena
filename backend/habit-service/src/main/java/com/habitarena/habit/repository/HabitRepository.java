package com.habitarena.habit.repository;

import com.habitarena.habit.entity.Habit;
import com.habitarena.habit.entity.HabitStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface HabitRepository extends JpaRepository<Habit, Long> {

    /** Lấy kèm danh mục và lịch lặp trong một câu truy vấn. */
    @EntityGraph(attributePaths = {"category", "schedule"})
    Optional<Habit> findWithDetailsById(Long id);

    /**
     * Đọc để sửa: khoá dòng tới hết transaction, để hai request đồng thời (ví dụ vừa lưu trữ vừa sửa)
     * không ghi đè trạng thái của nhau.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT h FROM Habit h WHERE h.id = :id")
    Optional<Habit> findByIdForUpdate(@Param("id") Long id);

    /** Thói quen ACTIVE có current_streak > 0, kèm lịch lặp. Chuỗi có thể đã đứt, xem {@link Habit#currentStreakOn}. */
    @Query("""
            SELECT h FROM Habit h JOIN FETCH h.schedule
            WHERE h.userId = :userId
              AND h.status = com.habitarena.habit.entity.HabitStatus.ACTIVE
              AND h.currentStreak > 0
            """)
    List<Habit> findActiveWithStreak(@Param("userId") Long userId);

    /** Thói quen của một người dùng, mới nhất trước. categoryId null = không lọc danh mục. */
    @Query("""
            SELECT h FROM Habit h JOIN FETCH h.category c JOIN FETCH h.schedule
            WHERE h.userId = :userId
              AND h.status IN :statuses
              AND (:categoryId IS NULL OR c.id = :categoryId)
            ORDER BY h.createdAt DESC, h.id DESC
            """)
    List<Habit> search(@Param("userId") Long userId, @Param("statuses") Collection<HabitStatus> statuses,
                       @Param("categoryId") Long categoryId);
}
