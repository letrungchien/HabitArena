package com.habitarena.habit.repository;

import com.habitarena.habit.entity.Habit;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface HabitRepository extends JpaRepository<Habit, Long> {

    /** Lấy kèm danh mục và lịch lặp trong một câu truy vấn. */
    @EntityGraph(attributePaths = {"category", "schedule"})
    Optional<Habit> findWithDetailsById(Long id);
}
