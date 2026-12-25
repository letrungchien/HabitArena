-- =============================================================================
-- V4 – Check-in hằng ngày (T038) theo ERD T005 và ADR-0004.
-- local_date là ngày địa phương của người dùng lúc check-in, do server tính và không tính lại khi họ đổi múi giờ.
-- UNIQUE (habit_id, local_date) chặn check-in trùng, kể cả khi nhiều request tới cùng lúc. Index này cũng phục vụ
-- lịch sử mới nhất trước (MySQL đọc ngược index) nên không cần thêm index (habit_id, local_date DESC).
-- =============================================================================

CREATE TABLE habit_check_ins (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    habit_id          BIGINT       NOT NULL,
    user_id           BIGINT       NOT NULL COMMENT 'Tham chiếu logic tới auth_db.users.id, lấy từ JWT',
    session_id        BIGINT       NULL COMMENT 'NULL nếu check-in một chạm',
    local_date        DATE         NOT NULL COMMENT 'Ngày địa phương theo múi giờ IANA của người dùng',
    achieved_value    INT          NOT NULL,
    is_completed      BOOLEAN      NOT NULL DEFAULT TRUE COMMENT 'Đạt mục tiêu tại lúc check-in',
    checked_in_at_utc TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    note              VARCHAR(500) NULL,
    CONSTRAINT pk_habit_check_ins PRIMARY KEY (id),
    CONSTRAINT uk_habit_checkins_habit_date UNIQUE (habit_id, local_date),
    CONSTRAINT fk_habit_checkins_habit FOREIGN KEY (habit_id) REFERENCES habits (id) ON DELETE CASCADE,
    CONSTRAINT fk_habit_checkins_session FOREIGN KEY (session_id) REFERENCES habit_sessions (id) ON DELETE SET NULL,
    CONSTRAINT ck_habit_checkins_achieved CHECK (achieved_value > 0),
    INDEX idx_habit_checkins_user_date (user_id, local_date),
    INDEX idx_habit_checkins_session (session_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
