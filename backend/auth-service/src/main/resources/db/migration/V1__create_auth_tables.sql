-- =============================================================================
-- V1 – Bảng của auth_db theo ERD T005 (habitarena.dbml)
-- Mọi TIMESTAMP lưu UTC (kết nối JDBC dùng serverTimezone=UTC).
-- Quy tắc Flyway: KHÔNG sửa file đã chạy; thay đổi cấu trúc thì thêm file V2, V3...
-- =============================================================================

CREATE TABLE roles (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    name        VARCHAR(50)  NOT NULL COMMENT 'MEMBER | CHALLENGE_HOST | SYSTEM_ADMIN',
    description VARCHAR(255) NULL,
    CONSTRAINT pk_roles PRIMARY KEY (id),
    CONSTRAINT uk_roles_name UNIQUE (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE users (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    role_id       BIGINT       NOT NULL,
    email         VARCHAR(150) NOT NULL,
    password_hash VARCHAR(255) NOT NULL COMMENT 'BCrypt',
    is_active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT fk_users_role FOREIGN KEY (role_id) REFERENCES roles (id),
    INDEX idx_users_role_active (role_id, is_active)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE refresh_tokens (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    user_id    BIGINT       NOT NULL,
    token_hash VARCHAR(255) NOT NULL COMMENT 'SHA-256 của refresh token, không lưu token gốc',
    expires_at TIMESTAMP    NOT NULL,
    revoked    BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_refresh_tokens PRIMARY KEY (id),
    CONSTRAINT uk_refresh_tokens_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    INDEX idx_refresh_tokens_user_revoked (user_id, revoked, expires_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE user_profiles (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    user_id          BIGINT       NOT NULL,
    display_name     VARCHAR(100) NOT NULL,
    avatar_url       VARCHAR(500) NULL,
    timezone_iana    VARCHAR(64)  NOT NULL DEFAULT 'Asia/Ho_Chi_Minh',
    reminder_enabled BOOLEAN      NOT NULL DEFAULT TRUE,
    reminder_hour    TINYINT      NOT NULL DEFAULT 21,
    privacy_level    VARCHAR(20)  NOT NULL DEFAULT 'FRIENDS',
    updated_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT pk_user_profiles PRIMARY KEY (id),
    CONSTRAINT uk_user_profiles_user UNIQUE (user_id),
    CONSTRAINT fk_user_profiles_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_user_profiles_reminder_hour CHECK (reminder_hour BETWEEN 0 AND 23),
    CONSTRAINT ck_user_profiles_privacy CHECK (privacy_level IN ('PUBLIC', 'FRIENDS', 'PRIVATE')),
    INDEX idx_user_profiles_reminder (reminder_enabled, timezone_iana, reminder_hour)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
