package com.habitarena.challenge.repository;

import com.habitarena.challenge.entity.ParticipantRole;
import com.habitarena.challenge.entity.ParticipantStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

/** Bảng challenge_participants. Mọi thao tác ghi đều gọi khi đã khoá dòng thử thách. */
@Repository
public class ParticipantRepository {

    private static final String PROGRESS = """
            SELECT p.*, COALESCE(x.total_xp, 0) AS total_xp, COALESCE(x.check_in_days, 0) AS check_in_days
            FROM challenge_participants p
            LEFT JOIN (SELECT user_id, SUM(delta_xp) AS total_xp, COUNT(DISTINCT local_date) AS check_in_days
                       FROM xp_ledger WHERE challenge_id = :challengeId GROUP BY user_id) x ON x.user_id = p.user_id
            WHERE p.challenge_id = :challengeId
            """;

    private final JdbcClient jdbcClient;

    public ParticipantRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public void insert(long challengeId, long userId, Long linkedHabitId, ParticipantRole role, Instant now) {
        jdbcClient.sql("""
                        INSERT INTO challenge_participants
                            (challenge_id, user_id, linked_habit_id, role_in_challenge, status, joined_at)
                        VALUES (?, ?, ?, ?, 'ACTIVE', ?)
                        """)
                .params(challengeId, userId, linkedHabitId, role.name(), LocalDateTime.ofInstant(now, ZoneOffset.UTC))
                .update();
    }

    /** Rỗng nếu chưa từng tham gia. */
    public Optional<ParticipantStatus> findStatus(long challengeId, long userId) {
        return jdbcClient.sql("SELECT status FROM challenge_participants WHERE challenge_id = ? AND user_id = ?")
                .params(challengeId, userId)
                .query((rs, row) -> ParticipantStatus.valueOf(rs.getString("status")))
                .optional();
    }

    /** Người đã rời tham gia lại: giữ ngày tham gia đầu tiên và XP cũ. */
    public void reactivate(long challengeId, long userId, long linkedHabitId) {
        jdbcClient.sql("""
                        UPDATE challenge_participants
                        SET status = 'ACTIVE', left_at = NULL, linked_habit_id = ?, current_streak = NULL
                        WHERE challenge_id = ? AND user_id = ?
                        """)
                .params(linkedHabitId, challengeId, userId)
                .update();
    }

    public void leave(long challengeId, long userId, Instant now) {
        jdbcClient.sql("""
                        UPDATE challenge_participants SET status = 'LEFT', left_at = ?
                        WHERE challenge_id = ? AND user_id = ?
                        """)
                .params(LocalDateTime.ofInstant(now, ZoneOffset.UTC), challengeId, userId)
                .update();
    }

    /** Streak đang lưu là của thói quen cũ nên phải xoá, trừ khi gắn lại đúng thói quen đó. */
    public void changeLinkedHabit(long challengeId, long userId, long linkedHabitId) {
        jdbcClient.sql("""
                        UPDATE challenge_participants SET linked_habit_id = :habitId, current_streak = NULL
                        WHERE challenge_id = :challengeId AND user_id = :userId
                          AND NOT (linked_habit_id <=> :habitId)
                        """)
                .param("habitId", linkedHabitId)
                .param("challengeId", challengeId)
                .param("userId", userId)
                .update();
    }

    /** Host trước, rồi theo thứ tự tham gia. status null = cả người đã rời. */
    public List<Progress> findProgress(long challengeId, ParticipantStatus status) {
        String order = " ORDER BY p.role_in_challenge = 'HOST' DESC, p.joined_at, p.id";
        var query = status == null
                ? jdbcClient.sql(PROGRESS + order)
                : jdbcClient.sql(PROGRESS + " AND p.status = :status" + order).param("status", status.name());
        return query.param("challengeId", challengeId).query(ParticipantRepository::toProgress).list();
    }

    public Optional<Progress> findProgressOf(long challengeId, long userId) {
        return jdbcClient.sql(PROGRESS + " AND p.user_id = :userId")
                .param("challengeId", challengeId).param("userId", userId)
                .query(ParticipantRepository::toProgress).optional();
    }

    private static Progress toProgress(ResultSet rs, int row) throws SQLException {
        LocalDateTime leftAt = rs.getObject("left_at", LocalDateTime.class);
        return new Progress(rs.getLong("user_id"), ParticipantRole.valueOf(rs.getString("role_in_challenge")),
                ParticipantStatus.valueOf(rs.getString("status")), rs.getObject("linked_habit_id", Long.class),
                rs.getObject("joined_at", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                leftAt == null ? null : leftAt.toInstant(ZoneOffset.UTC),
                rs.getLong("total_xp"), rs.getInt("check_in_days"));
    }

    public record Progress(long userId, ParticipantRole role, ParticipantStatus status, Long linkedHabitId,
                           Instant joinedAt, Instant leftAt, long totalXp, int checkInDays) {
    }
}
