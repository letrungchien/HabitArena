-- =============================================================================
-- V3 – Múi giờ của thử thách (T053) và ngày check-in của từng dòng XP (T055).
-- =============================================================================

-- Quyết định lúc nào thử thách sang ngày mới để đổi trạng thái; lấy từ múi giờ của host khi tạo
ALTER TABLE challenges
    ADD COLUMN timezone_iana VARCHAR(64) NOT NULL DEFAULT 'Asia/Ho_Chi_Minh' COMMENT 'Múi giờ IANA của host lúc tạo'
        AFTER end_date;

-- Để đếm số ngày đã check-in. NULL với dòng không đến từ check-in (MANUAL_ADJUSTMENT)
ALTER TABLE xp_ledger
    ADD COLUMN local_date DATE NULL COMMENT 'Ngày check-in theo giờ người dùng' AFTER reason;

-- Dòng cũ không lưu ngày: suy ra từ giờ ghi, theo múi giờ mặc định UTC+7
UPDATE xp_ledger SET local_date = DATE(created_at + INTERVAL 7 HOUR) WHERE reason = 'DAILY_CHECK_IN';
