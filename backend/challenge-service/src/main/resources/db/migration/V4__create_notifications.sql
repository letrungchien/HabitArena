-- =============================================================================
-- V4 – Trung tâm thông báo (T058, US-09.2, US-09.3) theo ERD T005.
-- =============================================================================

CREATE TABLE notifications (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    user_id    BIGINT       NOT NULL COMMENT 'Người nhận, tham chiếu logic tới auth_db.users.id',
    ref_id     BIGINT       NOT NULL COMMENT 'habit_id (STREAK_AT_RISK) | check_in_id | challenge_id',
    local_date DATE         NOT NULL COMMENT 'Ngày địa phương của sự việc được báo',
    notif_type VARCHAR(40)  NOT NULL,
    title      VARCHAR(150) NOT NULL,
    message    VARCHAR(500) NOT NULL,
    is_read    BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_notifications PRIMARY KEY (id),
    -- Mỗi thói quen chỉ được nhắc một lần mỗi ngày, kể cả khi event bị giao lặp (ADR-0006)
    CONSTRAINT uk_notifications_dedup UNIQUE (user_id, ref_id, local_date, notif_type),
    CONSTRAINT ck_notifications_type
        CHECK (notif_type IN ('STREAK_AT_RISK', 'CHALLENGE_CHECKIN', 'LEADERBOARD_RANK_UP', 'SYSTEM')),
    INDEX idx_notifications_user_read_created (user_id, is_read, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
