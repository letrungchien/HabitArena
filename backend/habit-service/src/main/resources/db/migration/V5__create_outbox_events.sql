-- =============================================================================
-- V5 – Transactional Outbox (T045, T046) theo ERD T005, ADR-0002 và ADR-0006.
-- Event được ghi cùng transaction với dữ liệu nghiệp vụ; relay (T047) đọc dòng NEW theo created_at rồi gửi lên Kafka.
-- UNIQUE (event_id) còn chặn nhắc trùng: event nhắc chuỗi có id cố định rem-{userId}-{habitId}-{localDate}.
-- =============================================================================

CREATE TABLE outbox_events (
    id              BIGINT      NOT NULL AUTO_INCREMENT,
    event_id        VARCHAR(64) NOT NULL COMMENT 'UUID v4, hoặc rem-{userId}-{habitId}-{localDate} với nhắc chuỗi',
    aggregate_type  VARCHAR(50) NOT NULL COMMENT 'HABIT_CHECK_IN | STREAK_REMINDER',
    aggregate_id    BIGINT      NOT NULL COMMENT 'id check-in, hoặc id thói quen với nhắc chuỗi',
    event_type      VARCHAR(80) NOT NULL COMMENT 'CheckInCompleted | StreakAtRiskReminder',
    payload_version VARCHAR(16) NOT NULL DEFAULT 'v1',
    payload_json    JSON        NOT NULL COMMENT 'Nguyên message gửi lên Kafka',
    status          VARCHAR(20) NOT NULL DEFAULT 'NEW',
    retry_count     INT         NOT NULL DEFAULT 0,
    created_at      TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    published_at    TIMESTAMP   NULL,
    CONSTRAINT pk_outbox_events PRIMARY KEY (id),
    CONSTRAINT uk_outbox_event_id UNIQUE (event_id),
    CONSTRAINT ck_outbox_status CHECK (status IN ('NEW', 'PUBLISHED', 'FAILED')),
    INDEX idx_outbox_status_created (status, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
