package com.habitarena.habit.repository;

import com.habitarena.habit.entity.HabitSession;
import com.habitarena.habit.entity.SessionStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface HabitSessionRepository extends JpaRepository<HabitSession, Long> {

    /** Khoá dòng tới hết transaction để hai thao tác cùng lúc trên một phiên không cộng thời gian hai lần. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM HabitSession s WHERE s.id = :id")
    Optional<HabitSession> findByIdForUpdate(@Param("id") Long id);

    /** Đọc không khoá để khoá được dòng thói quen trước dòng phiên. */
    @Query("SELECT s.habitId FROM HabitSession s WHERE s.id = :id")
    Optional<Long> findHabitIdById(@Param("id") Long id);

    /** Id phiên chưa kết thúc của thói quen, kể cả phiên đã quá hạn mà job chưa kịp đóng. */
    @Query("SELECT s.id FROM HabitSession s WHERE s.habitId = :habitId AND s.status IN :statuses")
    Optional<Long> findIdByHabitIdAndStatusIn(@Param("habitId") Long habitId,
                                              @Param("statuses") Collection<SessionStatus> statuses);

    /** Phiên của người dùng theo trạng thái và còn hạn tại thời điểm now. */
    List<HabitSession> findByUserIdAndStatusInAndExpiresAtGreaterThanEqual(
            Long userId, Collection<SessionStatus> statuses, Instant now);

    Optional<HabitSession> findByHabitIdAndStatusInAndExpiresAtGreaterThanEqual(
            Long habitId, Collection<SessionStatus> statuses, Instant now);

    @Query("SELECT s.id FROM HabitSession s WHERE s.status IN :statuses AND s.expiresAt < :now")
    List<Long> findExpiredIds(@Param("statuses") Collection<SessionStatus> statuses, @Param("now") Instant now);

    /** Thời lượng trung bình của các phiên hoàn thành từ thời điểm này, null nếu không có phiên nào. */
    @Query("SELECT AVG(s.accumulatedSec) FROM HabitSession s WHERE s.habitId = :habitId "
            + "AND s.status = com.habitarena.habit.entity.SessionStatus.COMPLETED AND s.endedAt >= :from")
    Double averageCompletedSec(@Param("habitId") Long habitId, @Param("from") Instant from);

    /** Kiểm tra lại trạng thái khi ghi: phiên có thể vừa được người dùng huỷ sau lúc quét. */
    @Modifying
    @Query("""
            UPDATE HabitSession s
            SET s.status = com.habitarena.habit.entity.SessionStatus.EXPIRED, s.endedAt = s.expiresAt
            WHERE s.id IN :ids AND s.status IN :statuses
            """)
    int expireByIds(@Param("ids") Collection<Long> ids, @Param("statuses") Collection<SessionStatus> statuses);
}
