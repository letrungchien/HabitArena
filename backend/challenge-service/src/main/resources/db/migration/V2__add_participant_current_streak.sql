-- =============================================================================
-- V2 – Chuỗi streak gần nhất của từng thành viên, hiện trên bảng xếp hạng (T051, US-08.2).
-- Lấy từ event CheckInCompleted; NULL khi chưa có check-in nào được cộng XP trong thử thách.
-- =============================================================================

ALTER TABLE challenge_participants
    ADD COLUMN current_streak INT NULL COMMENT 'Streak trong event CheckInCompleted gần nhất' AFTER linked_habit_id;
