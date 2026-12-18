package com.habitarena.habit.repository;

import com.habitarena.habit.entity.Habit;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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
}
