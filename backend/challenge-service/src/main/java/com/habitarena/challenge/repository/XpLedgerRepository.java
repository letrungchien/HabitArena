package com.habitarena.challenge.repository;

import com.habitarena.challenge.event.CheckInCompleted;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/** Bảng xp_ledger: sổ cái XP, chỉ thêm dòng mới, không sửa và không xoá. */
@Repository
public class XpLedgerRepository {

    private final JdbcClient jdbcClient;

    public XpLedgerRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /**
     * Cộng XP của một check-in cho mọi thử thách mà người dùng gắn thói quen này (US-08.1), mỗi thử thách một
     * dòng. Trả về số thử thách được cộng.
     *
     * Mỗi người chỉ được cộng XP một lần mỗi ngày trong một thử thách, tính check-in đến trước: đổi thói quen gắn kèm
     * rồi check-in tiếp không được thêm XP. Event của một người luôn vào cùng partition nên được xử lý lần lượt.
     *
     * "Đang diễn ra" xét theo ngày check-in chứ không theo cột status: status đổi lúc nửa đêm của host, còn người
     * ở múi giờ khác có thể bắt đầu sớm hơn hoặc kết thúc muộn hơn, và Kafka có thể giao event trễ.
     */
    public int addCheckInXp(String eventId, CheckInCompleted checkIn, Instant now) {
        return jdbcClient.sql("""
                        INSERT INTO xp_ledger (event_id, user_id, challenge_id, delta_xp, reason, local_date, created_at)
                        SELECT :eventId, p.user_id, p.challenge_id, :deltaXp, 'DAILY_CHECK_IN', :localDate, :now
                        FROM challenge_participants p
                        JOIN challenges c ON c.id = p.challenge_id
                        WHERE p.user_id = :userId AND p.linked_habit_id = :habitId AND p.status = 'ACTIVE'
                          AND c.status <> 'CANCELLED' AND :localDate BETWEEN c.start_date AND c.end_date
                          AND NOT EXISTS (SELECT 1 FROM xp_ledger x
                                          WHERE x.challenge_id = p.challenge_id
                                            AND (x.event_id = :eventId
                                                 OR (x.user_id = p.user_id AND x.local_date = :localDate)))
                        """)
                .param("eventId", eventId)
                .param("deltaXp", checkIn.baseXp() + checkIn.streakBonusXp())
                .param("now", LocalDateTime.ofInstant(now, ZoneOffset.UTC))
                .param("userId", checkIn.userId())
                .param("habitId", checkIn.habitId())
                .param("localDate", checkIn.localDate())
                .update();
    }

    /** Ghi streak mới nhất cho các thử thách vừa được cộng XP từ event này, để hiện trên bảng xếp hạng. */
    public void updateStreaks(String eventId, int currentStreak) {
        jdbcClient.sql("""
                        UPDATE challenge_participants p
                        JOIN xp_ledger x ON x.challenge_id = p.challenge_id AND x.user_id = p.user_id
                        SET p.current_streak = ?
                        WHERE x.event_id = ?
                        """)
                .params(currentStreak, eventId)
                .update();
    }
}
