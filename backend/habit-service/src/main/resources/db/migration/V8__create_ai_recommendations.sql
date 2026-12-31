-- =============================================================================
-- V8 – AI Coach (T064, T065) theo ERD T005 và ADR-0005.
-- Đề xuất chỉ đổi thói quen khi người dùng xác nhận. So với ERD có thêm current_target, current_days_mask (giá trị lúc
-- phân tích, để hiện đối chiếu và phát hiện thói quen đã bị sửa) và suggested_days_mask (đúng những ngày sẽ áp dụng).
-- ai_daily_usage đếm số lần phân tích mỗi ngày, kể cả lần AI trả lời sai, vì các lần đó cũng tốn phí.
-- =============================================================================

CREATE TABLE ai_recommendations (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    user_id             BIGINT       NOT NULL COMMENT 'Tham chiếu logic tới auth_db.users.id, lấy từ JWT',
    habit_id            BIGINT       NOT NULL,
    summary_text        TEXT         NOT NULL,
    current_target      INT          NOT NULL,
    suggested_target    INT          NOT NULL,
    current_days_mask   TINYINT      NOT NULL COMMENT 'T2=1, T3=2, T4=4, T5=8, T6=16, T7=32, CN=64',
    suggested_days_mask TINYINT      NOT NULL,
    suggested_days      TINYINT      NOT NULL COMMENT 'Số ngày/tuần 1..7',
    rationale           VARCHAR(500) NULL,
    status              VARCHAR(30)  NOT NULL DEFAULT 'PENDING_CONFIRMATION',
    created_at          TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    confirmed_at        TIMESTAMP    NULL,
    CONSTRAINT pk_ai_recommendations PRIMARY KEY (id),
    CONSTRAINT fk_ai_rec_habit FOREIGN KEY (habit_id) REFERENCES habits (id) ON DELETE CASCADE,
    CONSTRAINT ck_ai_rec_target CHECK (suggested_target > 0),
    CONSTRAINT ck_ai_rec_days CHECK (suggested_days BETWEEN 1 AND 7),
    CONSTRAINT ck_ai_rec_days_mask CHECK (suggested_days_mask BETWEEN 1 AND 127),
    CONSTRAINT ck_ai_rec_status CHECK (status IN ('PENDING_CONFIRMATION', 'ACCEPTED', 'REJECTED')),
    INDEX idx_ai_rec_user_status (user_id, status, created_at DESC)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE ai_daily_usage (
    user_id       BIGINT NOT NULL COMMENT 'Tham chiếu logic tới auth_db.users.id, lấy từ JWT',
    usage_date    DATE   NOT NULL COMMENT 'Ngày địa phương của người dùng',
    request_count INT    NOT NULL,
    CONSTRAINT pk_ai_daily_usage PRIMARY KEY (user_id, usage_date)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
