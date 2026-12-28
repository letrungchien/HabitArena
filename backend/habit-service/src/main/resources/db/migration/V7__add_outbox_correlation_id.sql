-- =============================================================================
-- V7 – Mã truy vết của request đã tạo event (T047). Relay gửi mã này trong header Kafka
-- để nối log từ check-in đến lúc cộng XP. NULL với event do job định kỳ tạo.
-- =============================================================================

ALTER TABLE outbox_events
    ADD COLUMN correlation_id VARCHAR(64) NULL AFTER payload_json;
