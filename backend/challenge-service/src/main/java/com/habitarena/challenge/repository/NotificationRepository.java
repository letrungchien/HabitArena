package com.habitarena.challenge.repository;

import com.habitarena.challenge.entity.Notification;
import com.habitarena.challenge.entity.NotificationType;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Bảng notifications. Mọi hàm đọc và sửa đều lọc theo người nhận. */
@Repository
public class NotificationRepository {

    private static final int MAX_TITLE = 150;
    private static final int MAX_MESSAGE = 500;

    private final JdbcClient jdbcClient;

    public NotificationRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /** Rỗng nếu người này đã có thông báo cùng loại về cùng một việc trong ngày đó. */
    public Optional<Notification> insert(long userId, NotificationType type, long refId, LocalDate localDate,
                                         String title, String message, Instant now) {
        // Cột TIMESTAMP chỉ lưu tới giây: cắt trước để bản đẩy qua WebSocket giống bản đọc lại qua REST
        Notification created = new Notification(null, userId, type, refId, localDate, truncate(title, MAX_TITLE),
                truncate(message, MAX_MESSAGE), false, now.truncatedTo(ChronoUnit.SECONDS));
        GeneratedKeyHolder key = new GeneratedKeyHolder();
        try {
            jdbcClient.sql("""
                            INSERT INTO notifications
                                (user_id, ref_id, local_date, notif_type, title, message, is_read, created_at)
                            VALUES (?, ?, ?, ?, ?, ?, FALSE, ?)
                            """)
                    .params(userId, refId, localDate, type.name(), created.title(), created.message(),
                            LocalDateTime.ofInstant(created.createdAt(), ZoneOffset.UTC))
                    .update(key);
        } catch (DuplicateKeyException ex) {
            return Optional.empty();
        }
        return Optional.of(new Notification(key.getKey().longValue(), userId, type, refId, localDate,
                created.title(), created.message(), false, created.createdAt()));
    }

    /**
     * Những người cần báo khi một check-in được cộng XP: thành viên ACTIVE khác trong các thử thách đó. Người chung
     * nhiều thử thách chỉ có một dòng.
     */
    public List<CheckInRecipient> findCheckInRecipients(String eventId) {
        return jdbcClient.sql("""
                        SELECT p.user_id, MIN(c.title) AS challenge_title
                        FROM xp_ledger x
                        JOIN challenges c ON c.id = x.challenge_id
                        JOIN challenge_participants p ON p.challenge_id = x.challenge_id
                        WHERE x.event_id = ? AND p.status = 'ACTIVE' AND p.user_id <> x.user_id
                        GROUP BY p.user_id
                        ORDER BY p.user_id
                        """)
                .param(eventId)
                .query((rs, row) -> new CheckInRecipient(rs.getLong("user_id"), rs.getString("challenge_title")))
                .list();
    }

    /** Mới nhất trước. type null = mọi loại. */
    public List<Notification> find(long userId, boolean unreadOnly, NotificationType type, int limit, long offset) {
        return jdbcClient.sql("SELECT *" + where(unreadOnly, type)
                        + " ORDER BY created_at DESC, id DESC LIMIT :limit OFFSET :offset")
                .params(params(userId, type))
                .param("limit", limit)
                .param("offset", offset)
                .query(NotificationRepository::toNotification)
                .list();
    }

    public long count(long userId, boolean unreadOnly, NotificationType type) {
        return jdbcClient.sql("SELECT COUNT(*)" + where(unreadOnly, type))
                .params(params(userId, type)).query(Long.class).single();
    }

    /** Rỗng nếu thông báo không tồn tại hoặc của người khác. */
    public Optional<Notification> findOwn(long id, long userId) {
        return jdbcClient.sql("SELECT * FROM notifications WHERE id = ? AND user_id = ?")
                .params(id, userId).query(NotificationRepository::toNotification).optional();
    }

    public void markRead(long id, long userId) {
        jdbcClient.sql("UPDATE notifications SET is_read = TRUE WHERE id = ? AND user_id = ?")
                .params(id, userId).update();
    }

    public int markAllRead(long userId) {
        return jdbcClient.sql("UPDATE notifications SET is_read = TRUE WHERE user_id = ? AND is_read = FALSE")
                .param(userId).update();
    }

    private static String where(boolean unreadOnly, NotificationType type) {
        return " FROM notifications WHERE user_id = :userId" + (unreadOnly ? " AND is_read = FALSE" : "")
                + (type == null ? "" : " AND notif_type = :type");
    }

    private static Map<String, Object> params(long userId, NotificationType type) {
        Map<String, Object> params = new HashMap<>(Map.of("userId", userId));
        if (type != null) {
            params.put("type", type.name());
        }
        return params;
    }

    private static String truncate(String text, int maxLength) {
        return text.length() <= maxLength ? text : text.substring(0, maxLength - 1) + "…";
    }

    private static Notification toNotification(ResultSet rs, int row) throws SQLException {
        return new Notification(rs.getLong("id"), rs.getLong("user_id"),
                NotificationType.valueOf(rs.getString("notif_type")), rs.getLong("ref_id"),
                rs.getObject("local_date", LocalDate.class), rs.getString("title"), rs.getString("message"),
                rs.getBoolean("is_read"), rs.getObject("created_at", LocalDateTime.class).toInstant(ZoneOffset.UTC));
    }

    public record CheckInRecipient(long userId, String challengeTitle) {
    }
}
