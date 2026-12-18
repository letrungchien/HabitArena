-- =============================================================================
-- V1 – Danh mục, thói quen và lịch lặp của habit_db theo ERD T005.
-- habit_sessions, habit_check_ins, outbox_events, ai_recommendations được thêm
-- bằng migration riêng khi làm tới (T035, T038...).
-- Mọi TIMESTAMP lưu UTC (kết nối JDBC dùng serverTimezone=UTC).
-- Quy tắc Flyway: KHÔNG sửa file đã chạy; thay đổi cấu trúc thì thêm file V3, V4...
-- =============================================================================

CREATE TABLE categories (
    id        BIGINT       NOT NULL AUTO_INCREMENT,
    name      VARCHAR(100) NOT NULL,
    slug      VARCHAR(100) NOT NULL,
    icon      VARCHAR(50)  NULL,
    is_active BOOLEAN      NOT NULL DEFAULT TRUE,
    CONSTRAINT pk_categories PRIMARY KEY (id),
    CONSTRAINT uk_categories_name UNIQUE (name),
    CONSTRAINT uk_categories_slug UNIQUE (slug),
    INDEX idx_categories_active (is_active)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE habits (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    user_id        BIGINT       NOT NULL COMMENT 'Tham chiếu logic tới auth_db.users.id, lấy từ JWT',
    category_id    BIGINT       NOT NULL,
    title          VARCHAR(150) NOT NULL,
    unit           VARCHAR(30)  NOT NULL COMMENT 'phút, trang, km, ly, lần...',
    target_value   INT          NOT NULL,
    status         VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    current_streak INT          NOT NULL DEFAULT 0,
    best_streak    INT          NOT NULL DEFAULT 0,
    created_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT pk_habits PRIMARY KEY (id),
    CONSTRAINT fk_habits_category FOREIGN KEY (category_id) REFERENCES categories (id) ON DELETE RESTRICT,
    CONSTRAINT ck_habits_target_value CHECK (target_value > 0),
    CONSTRAINT ck_habits_status CHECK (status IN ('ACTIVE', 'PAUSED', 'ARCHIVED')),
    INDEX idx_habits_user_status (user_id, status),
    INDEX idx_habits_user_streak (user_id, status, current_streak)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE habit_schedules (
    id                BIGINT      NOT NULL AUTO_INCREMENT,
    habit_id          BIGINT      NOT NULL,
    frequency_type    VARCHAR(20) NOT NULL DEFAULT 'DAILY',
    days_of_week_mask TINYINT     NOT NULL DEFAULT 127 COMMENT 'T2=1, T3=2, T4=4, T5=8, T6=16, T7=32, CN=64',
    start_date        DATE        NOT NULL,
    end_date          DATE        NULL COMMENT 'NULL = không giới hạn',
    CONSTRAINT pk_habit_schedules PRIMARY KEY (id),
    CONSTRAINT uk_habit_schedules_habit UNIQUE (habit_id),
    CONSTRAINT fk_habit_schedules_habit FOREIGN KEY (habit_id) REFERENCES habits (id) ON DELETE CASCADE,
    CONSTRAINT ck_habit_schedules_frequency CHECK (frequency_type IN ('DAILY', 'WEEKLY', 'CUSTOM')),
    CONSTRAINT ck_habit_schedules_days CHECK (days_of_week_mask BETWEEN 1 AND 127),
    CONSTRAINT ck_habit_schedules_dates CHECK (end_date IS NULL OR end_date >= start_date)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
