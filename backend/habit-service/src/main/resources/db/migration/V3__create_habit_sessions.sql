-- =============================================================================
-- V3 – Phiên bấm giờ (T035) theo ERD T005.
-- active_lock_key bằng habit_id khi phiên đang mở và NULL khi đã kết thúc. UNIQUE bỏ qua NULL
-- nên mỗi thói quen có tối đa một phiên mở, kể cả khi hai request start tới cùng lúc.
-- Cột phải là VIRTUAL (ERD ghi STORED): MySQL không cho ON DELETE CASCADE trên cột gốc của cột sinh STORED.
-- =============================================================================

CREATE TABLE habit_sessions (
    id              BIGINT      NOT NULL AUTO_INCREMENT,
    habit_id        BIGINT      NOT NULL,
    user_id         BIGINT      NOT NULL COMMENT 'Tham chiếu logic tới auth_db.users.id, lấy từ JWT',
    status          VARCHAR(20) NOT NULL DEFAULT 'RUNNING',
    started_at      TIMESTAMP   NOT NULL,
    last_resumed_at TIMESTAMP   NULL,
    ended_at        TIMESTAMP   NULL,
    accumulated_sec INT         NOT NULL DEFAULT 0 COMMENT 'Tổng giây đã chốt, không gồm đoạn đang chạy',
    expires_at      TIMESTAMP   NOT NULL,
    active_lock_key BIGINT GENERATED ALWAYS AS (
        CASE WHEN status IN ('RUNNING', 'PAUSED') THEN habit_id END
    ) VIRTUAL,
    CONSTRAINT pk_habit_sessions PRIMARY KEY (id),
    CONSTRAINT uk_habit_sessions_active UNIQUE (active_lock_key),
    CONSTRAINT fk_habit_sessions_habit FOREIGN KEY (habit_id) REFERENCES habits (id) ON DELETE CASCADE,
    CONSTRAINT ck_habit_sessions_status
        CHECK (status IN ('RUNNING', 'PAUSED', 'COMPLETED', 'EXPIRED', 'CANCELLED')),
    CONSTRAINT ck_habit_sessions_accumulated CHECK (accumulated_sec >= 0),
    INDEX idx_habit_sessions_user_status (user_id, status),
    INDEX idx_habit_sessions_expires (status, expires_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
