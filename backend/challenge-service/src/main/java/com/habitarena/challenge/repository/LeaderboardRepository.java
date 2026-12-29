package com.habitarena.challenge.repository;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Bảng xếp hạng tính từ MySQL, nguồn chuẩn (ADR-0003). Trên bảng là mọi thành viên ACTIVE, kể cả người chưa có
 * XP; người đã rời thì biến mất (US-07.4) nhưng xp_ledger của họ vẫn còn.
 */
@Repository
public class LeaderboardRepository {

    private final JdbcClient jdbcClient;

    public LeaderboardRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public List<MemberScore> findScores(long challengeId) {
        return jdbcClient.sql("""
                        SELECT p.user_id, COALESCE(SUM(x.delta_xp), 0) AS total_xp
                        FROM challenge_participants p
                        LEFT JOIN xp_ledger x ON x.challenge_id = p.challenge_id AND x.user_id = p.user_id
                        WHERE p.challenge_id = ? AND p.status = 'ACTIVE'
                        GROUP BY p.user_id
                        """)
                .param(challengeId)
                .query((rs, row) -> new MemberScore(rs.getLong("user_id"), rs.getLong("total_xp")))
                .list();
    }

    /** Rỗng nếu người này không còn là thành viên ACTIVE. */
    public Optional<MemberScore> findScore(long challengeId, long userId) {
        return jdbcClient.sql("""
                        SELECT p.user_id, (SELECT COALESCE(SUM(x.delta_xp), 0) FROM xp_ledger x
                                           WHERE x.challenge_id = p.challenge_id AND x.user_id = p.user_id) AS total_xp
                        FROM challenge_participants p
                        WHERE p.challenge_id = ? AND p.user_id = ? AND p.status = 'ACTIVE'
                        """)
                .params(challengeId, userId)
                .query((rs, row) -> new MemberScore(rs.getLong("user_id"), rs.getLong("total_xp")))
                .optional();
    }

    /** Streak gần nhất theo userId; người chưa có streak thì không có trong map. */
    public Map<Long, Integer> findStreaks(long challengeId, Collection<Long> userIds) {
        Map<Long, Integer> streaks = new HashMap<>();
        if (userIds.isEmpty()) {
            return streaks;
        }
        jdbcClient.sql("""
                        SELECT user_id, current_streak FROM challenge_participants
                        WHERE challenge_id = :challengeId AND user_id IN (:userIds) AND current_streak IS NOT NULL
                        """)
                .param("challengeId", challengeId)
                .param("userIds", userIds)
                .query(rs -> {
                    streaks.put(rs.getLong("user_id"), rs.getInt("current_streak"));
                });
        return streaks;
    }

    /** Quan hệ của một người với thử thách, rỗng nếu thử thách không tồn tại. */
    public Optional<Viewer> findViewer(long challengeId, long userId) {
        return jdbcClient.sql("""
                        SELECT c.host_user_id, p.status
                        FROM challenges c
                        LEFT JOIN challenge_participants p ON p.challenge_id = c.id AND p.user_id = ?
                        WHERE c.id = ?
                        """)
                .params(userId, challengeId)
                .query((rs, row) -> new Viewer(rs.getLong("host_user_id") == userId, rs.getString("status")))
                .optional();
    }

    public boolean challengeExists(long challengeId) {
        return jdbcClient.sql("SELECT COUNT(*) FROM challenges WHERE id = ?")
                .param(challengeId).query(Integer.class).single() > 0;
    }

    public List<Long> findActiveChallengeIds() {
        return jdbcClient.sql("SELECT id FROM challenges WHERE status = 'ACTIVE' ORDER BY id").query(Long.class).list();
    }

    /** Các thử thách đã được cộng XP từ một event. */
    public List<Long> findChallengeIdsByEvent(String eventId) {
        return jdbcClient.sql("SELECT challenge_id FROM xp_ledger WHERE event_id = ?")
                .param(eventId).query(Long.class).list();
    }

    /** @param participantStatus ACTIVE, LEFT hoặc null nếu chưa từng tham gia */
    public record Viewer(boolean host, String participantStatus) {

        public boolean canView() {
            return host || participantStatus != null;
        }

        public boolean active() {
            return "ACTIVE".equals(participantStatus);
        }
    }
}
