package com.habitarena.habit.repository;

import com.habitarena.habit.entity.AiRecommendation;
import com.habitarena.habit.entity.RecommendationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;

public interface AiRecommendationRepository extends JpaRepository<AiRecommendation, Long> {

    /** Chỉ lấy id để khoá được dòng thói quen trước khi đọc đề xuất. */
    @Query("SELECT r.habitId FROM AiRecommendation r WHERE r.id = :id")
    Optional<Long> findHabitIdById(@Param("id") Long id);

    boolean existsByHabitIdAndIdGreaterThan(Long habitId, Long id);

    /** Đề xuất của một người dùng, mới nhất trước. habitId, status null = không lọc. */
    @Query("""
            SELECT r FROM AiRecommendation r
            WHERE r.userId = :userId
              AND (:habitId IS NULL OR r.habitId = :habitId)
              AND (:status IS NULL OR r.status = :status)
            ORDER BY r.id DESC
            """)
    Page<AiRecommendation> search(@Param("userId") Long userId, @Param("habitId") Long habitId,
                                  @Param("status") RecommendationStatus status, Pageable pageable);

    // Bảng ai_daily_usage: tăng bằng một câu lệnh để hai request cùng lúc không cùng lọt qua giới hạn

    @Modifying
    @Query(value = "INSERT INTO ai_daily_usage (user_id, usage_date, request_count) VALUES (:userId, :date, 1) "
            + "ON DUPLICATE KEY UPDATE request_count = request_count + 1", nativeQuery = true)
    void incrementUsage(@Param("userId") Long userId, @Param("date") LocalDate date);

    @Query(value = "SELECT request_count FROM ai_daily_usage WHERE user_id = :userId AND usage_date = :date",
            nativeQuery = true)
    int findUsage(@Param("userId") Long userId, @Param("date") LocalDate date);

    @Modifying
    @Query(value = "UPDATE ai_daily_usage SET request_count = request_count - 1 "
            + "WHERE user_id = :userId AND usage_date = :date AND request_count > 0", nativeQuery = true)
    void decrementUsage(@Param("userId") Long userId, @Param("date") LocalDate date);
}
