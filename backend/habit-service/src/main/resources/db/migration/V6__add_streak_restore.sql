-- =============================================================================
-- V6 – Khôi phục chuỗi: mỗi thói quen được cứu chuỗi đúng một lần.
-- lost_streak và lost_gap_end nhớ chuỗi vừa đứt, để vẫn khôi phục được sau khi người dùng đã check-in lại.
-- Chuỗi đứt và đã check-in lại trước V6 thì không có dữ liệu này nên không khôi phục được.
-- =============================================================================

ALTER TABLE habits
    ADD COLUMN lost_streak             INT  NOT NULL DEFAULT 0 COMMENT 'Độ dài chuỗi ngay trước chuỗi hiện tại' AFTER best_streak,
    ADD COLUMN lost_gap_end            DATE NULL COMMENT 'Ngày cuối của khoảng bỏ lỡ giữa hai chuỗi' AFTER lost_streak,
    ADD COLUMN streak_restored_through DATE NULL COMMENT 'Ngày cuối của khoảng bỏ lỡ đã được bỏ qua; khác NULL = đã dùng lượt khôi phục' AFTER lost_gap_end;
