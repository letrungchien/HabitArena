package com.habitarena.challenge.repository;

import com.habitarena.challenge.entity.Challenge;
import com.habitarena.challenge.entity.ChallengeStatus;
import com.habitarena.challenge.entity.ParticipantRole;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Bảng challenges. Các hàm "ForUpdate" khoá dòng tới hết transaction, luôn khoá thử thách trước thành viên. */
@Repository
public class ChallengeRepository {

    private static final String VIEW_FROM = """
             FROM challenges c
             LEFT JOIN challenge_participants p ON p.challenge_id = c.id AND p.user_id = :userId AND p.status = 'ACTIVE'
            """;
    private static final String VIEW_SELECT = """
            SELECT c.*, p.role_in_challenge, p.linked_habit_id,
                   (SELECT COUNT(*) FROM challenge_participants a
                    WHERE a.challenge_id = c.id AND a.status = 'ACTIVE') AS participant_count
            """ + VIEW_FROM;

    private final JdbcClient jdbcClient;

    public ChallengeRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /** Trùng mã mời thì ném DuplicateKeyException. */
    public long insert(long hostUserId, String title, String description, String inviteCode, String targetRule,
                       LocalDate startDate, LocalDate endDate, ZoneId timezone, ChallengeStatus status, Instant now) {
        GeneratedKeyHolder key = new GeneratedKeyHolder();
        jdbcClient.sql("""
                        INSERT INTO challenges (host_user_id, title, description, invite_code, target_rule, start_date,
                                                end_date, timezone_iana, status, created_at, updated_at)
                        VALUES (:host, :title, :description, :inviteCode, :targetRule, :startDate,
                                :endDate, :timezone, :status, :now, :now)
                        """)
                .param("host", hostUserId)
                .param("title", title)
                .param("description", description)
                .param("inviteCode", inviteCode)
                .param("targetRule", targetRule)
                .param("startDate", startDate)
                .param("endDate", endDate)
                .param("timezone", timezone.getId())
                .param("status", status.name())
                .param("now", LocalDateTime.ofInstant(now, ZoneOffset.UTC))
                .update(key);
        return key.getKey().longValue();
    }

    public void update(long id, String title, String description, String targetRule, LocalDate startDate,
                       LocalDate endDate, ChallengeStatus status) {
        jdbcClient.sql("""
                        UPDATE challenges SET title = ?, description = ?, target_rule = ?, start_date = ?, end_date = ?,
                                              status = ?
                        WHERE id = ?
                        """)
                .params(title, description, targetRule, startDate, endDate, status.name(), id)
                .update();
    }

    public void cancel(long id) {
        jdbcClient.sql("UPDATE challenges SET status = 'CANCELLED' WHERE id = ?").param(id).update();
    }

    /** Trùng mã mời thì ném DuplicateKeyException. */
    public void updateInviteCode(long id, String inviteCode) {
        jdbcClient.sql("UPDATE challenges SET invite_code = ? WHERE id = ?").params(inviteCode, id).update();
    }

    public Optional<Challenge> findByIdForUpdate(long id) {
        return jdbcClient.sql("SELECT * FROM challenges WHERE id = ? FOR UPDATE")
                .param(id).query(ChallengeRepository::toChallenge).optional();
    }

    public Optional<Challenge> findByInviteCode(String inviteCode) {
        return jdbcClient.sql("SELECT * FROM challenges WHERE invite_code = ?")
                .param(inviteCode).query(ChallengeRepository::toChallenge).optional();
    }

    /**
     * Số thử thách chưa kết thúc của host. Khoá cả khoảng index của host nên hai lần tạo đồng thời không cùng lọt
     * qua giới hạn: một bên phải chờ, hoặc bị MySQL báo deadlock và phải thử lại.
     */
    public int countOpenForUpdate(long hostUserId) {
        return jdbcClient.sql("""
                        SELECT id FROM challenges
                        WHERE host_user_id = ? AND status IN ('UPCOMING', 'ACTIVE') FOR UPDATE
                        """)
                .param(hostUserId).query(Long.class).list().size();
    }

    // ---------------------------------------------------------------- Đổi trạng thái theo ngày

    /** Các thử thách có thể đã tới lúc đổi trạng thái ở ít nhất một múi giờ. */
    public List<Challenge> findDueForStatusChange(LocalDate latestDateOnEarth) {
        return jdbcClient.sql("""
                        SELECT * FROM challenges
                        WHERE (status = 'UPCOMING' AND start_date <= :date) OR (status = 'ACTIVE' AND end_date < :date)
                        """)
                .param("date", latestDateOnEarth).query(ChallengeRepository::toChallenge).list();
    }

    /** Không làm gì nếu host vừa hủy hoặc đổi ngày sau khi job đọc. */
    public boolean changeStatus(Challenge read, ChallengeStatus newStatus) {
        return jdbcClient.sql("""
                        UPDATE challenges SET status = ?
                        WHERE id = ? AND status = ? AND start_date = ? AND end_date = ?
                        """)
                .params(newStatus.name(), read.id(), read.status().name(), read.startDate(), read.endDate())
                .update() > 0;
    }

    // ---------------------------------------------------------------- Xem

    public Optional<ChallengeView> findView(long id, long userId) {
        return jdbcClient.sql(VIEW_SELECT + " WHERE c.id = :id")
                .param("userId", userId).param("id", id).query(ChallengeRepository::toView).optional();
    }

    /** Mới tạo trước. */
    public List<ChallengeView> findViews(long userId, Scope scope, ChallengeStatus status, int limit, long offset) {
        return jdbcClient.sql(VIEW_SELECT + where(scope, status) + " ORDER BY c.id DESC LIMIT :limit OFFSET :offset")
                .params(params(userId, status))
                .param("limit", limit)
                .param("offset", offset)
                .query(ChallengeRepository::toView)
                .list();
    }

    public long countViews(long userId, Scope scope, ChallengeStatus status) {
        return jdbcClient.sql("SELECT COUNT(*)" + VIEW_FROM + where(scope, status))
                .params(params(userId, status)).query(Long.class).single();
    }

    private static String where(Scope scope, ChallengeStatus status) {
        String condition = switch (scope) {
            case ALL -> " WHERE (c.host_user_id = :userId OR p.id IS NOT NULL)";
            case HOSTED -> " WHERE c.host_user_id = :userId";
            case JOINED -> " WHERE c.host_user_id <> :userId AND p.id IS NOT NULL";
        };
        return status == null ? condition : condition + " AND c.status = :status";
    }

    private static Map<String, Object> params(long userId, ChallengeStatus status) {
        Map<String, Object> params = new HashMap<>(Map.of("userId", userId));
        if (status != null) {
            params.put("status", status.name());
        }
        return params;
    }

    private static ChallengeView toView(ResultSet rs, int row) throws SQLException {
        String role = rs.getString("role_in_challenge");
        return new ChallengeView(toChallenge(rs, row), rs.getInt("participant_count"),
                role == null ? null : ParticipantRole.valueOf(role), rs.getObject("linked_habit_id", Long.class));
    }

    private static Challenge toChallenge(ResultSet rs, int row) throws SQLException {
        return new Challenge(rs.getLong("id"), rs.getLong("host_user_id"), rs.getString("title"),
                rs.getString("description"), rs.getString("invite_code"), rs.getString("target_rule"),
                rs.getObject("start_date", LocalDate.class), rs.getObject("end_date", LocalDate.class),
                ZoneId.of(rs.getString("timezone_iana")), ChallengeStatus.valueOf(rs.getString("status")),
                rs.getObject("created_at", LocalDateTime.class).toInstant(ZoneOffset.UTC));
    }

    /** HOSTED: tôi tạo; JOINED: tôi đang tham gia thử thách của người khác; ALL: cả hai. */
    public enum Scope {
        ALL, HOSTED, JOINED
    }

    /** @param participantRole vai trò của người xem, null nếu không phải thành viên ACTIVE */
    public record ChallengeView(Challenge challenge, int participantCount, ParticipantRole participantRole,
                                Long linkedHabitId) {
    }
}
