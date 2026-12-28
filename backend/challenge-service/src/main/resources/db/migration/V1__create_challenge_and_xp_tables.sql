-- =============================================================================
-- V1 – Thử thách, thành viên và sổ cái XP của challenge_db theo ERD T005 (T048).
-- notifications được thêm bằng migration riêng khi làm tới (T058).
-- Mọi TIMESTAMP lưu UTC (kết nối JDBC dùng serverTimezone=UTC), code tự ghi thời gian theo Clock.
-- Quy tắc Flyway: KHÔNG sửa file đã chạy; thay đổi cấu trúc thì thêm file V2, V3...
-- =============================================================================

CREATE TABLE challenges (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    host_user_id BIGINT       NOT NULL COMMENT 'Tham chiếu logic tới auth_db.users.id',
    title        VARCHAR(150) NOT NULL,
    description  TEXT         NULL,
    invite_code  VARCHAR(32)  NOT NULL,
    target_rule  VARCHAR(255) NOT NULL COMMENT 'Ví dụ: Check-in tối thiểu 5 ngày/tuần',
    start_date   DATE         NOT NULL,
    end_date     DATE         NOT NULL,
    status       VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT pk_challenges PRIMARY KEY (id),
    CONSTRAINT uk_challenges_invite_code UNIQUE (invite_code),
    CONSTRAINT ck_challenges_dates CHECK (end_date >= start_date),
    CONSTRAINT ck_challenges_status CHECK (status IN ('UPCOMING', 'ACTIVE', 'COMPLETED', 'CANCELLED')),
    INDEX idx_challenges_host_status (host_user_id, status),
    INDEX idx_challenges_status_dates (status, start_date, end_date)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE challenge_participants (
    id                BIGINT      NOT NULL AUTO_INCREMENT,
    challenge_id      BIGINT      NOT NULL,
    user_id           BIGINT      NOT NULL COMMENT 'Tham chiếu logic tới auth_db.users.id',
    linked_habit_id   BIGINT      NULL COMMENT 'Tham chiếu logic tới habit_db.habits.id; check-in thói quen này được cộng XP',
    role_in_challenge VARCHAR(20) NOT NULL DEFAULT 'MEMBER',
    status            VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    joined_at         TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    left_at           TIMESTAMP   NULL,
    CONSTRAINT pk_challenge_participants PRIMARY KEY (id),
    CONSTRAINT uk_challenge_participants_pair UNIQUE (challenge_id, user_id),
    CONSTRAINT fk_participants_challenge FOREIGN KEY (challenge_id) REFERENCES challenges (id) ON DELETE CASCADE,
    CONSTRAINT ck_participants_role CHECK (role_in_challenge IN ('HOST', 'MEMBER')),
    CONSTRAINT ck_participants_status CHECK (status IN ('ACTIVE', 'LEFT')),
    INDEX idx_participants_user_status (user_id, status),
    INDEX idx_participants_habit (linked_habit_id, status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Sổ cái chỉ INSERT, là nguồn chuẩn để dựng lại leaderboard (ADR-0003)
CREATE TABLE xp_ledger (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    event_id     VARCHAR(64)  NOT NULL COMMENT 'eventId từ Kafka',
    user_id      BIGINT       NOT NULL COMMENT 'Tham chiếu logic tới auth_db.users.id',
    challenge_id BIGINT       NOT NULL,
    delta_xp     INT          NOT NULL,
    reason       VARCHAR(100) NOT NULL COMMENT 'DAILY_CHECK_IN | MANUAL_ADJUSTMENT',
    created_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_xp_ledger PRIMARY KEY (id),
    CONSTRAINT uk_xp_ledger_event_challenge UNIQUE (event_id, challenge_id),
    CONSTRAINT fk_xp_ledger_challenge FOREIGN KEY (challenge_id) REFERENCES challenges (id) ON DELETE CASCADE,
    CONSTRAINT ck_xp_ledger_delta CHECK (delta_xp <> 0),
    INDEX idx_xp_ledger_challenge_user (challenge_id, user_id),
    INDEX idx_xp_ledger_user_created (user_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE processed_events (
    event_id       VARCHAR(64) NOT NULL,
    consumer_group VARCHAR(80) NOT NULL,
    processed_at   TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_processed_events PRIMARY KEY (event_id, consumer_group),
    INDEX idx_processed_events_time (processed_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
