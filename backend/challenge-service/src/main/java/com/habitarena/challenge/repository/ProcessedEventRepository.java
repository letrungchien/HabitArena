package com.habitarena.challenge.repository;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/** Bảng processed_events: những event mà từng consumer group đã xử lý xong (ADR-0002). */
@Repository
public class ProcessedEventRepository {

    private final JdbcClient jdbcClient;

    public ProcessedEventRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /**
     * Ghi nhận event trong transaction đang mở, trả về false nếu đã xử lý trước đó. Hai transaction cùng ghi một
     * event thì transaction sau chờ transaction trước commit hoặc rollback rồi mới có kết quả.
     */
    public boolean markProcessed(String eventId, String consumerGroup, Instant now) {
        try {
            jdbcClient.sql("INSERT INTO processed_events (event_id, consumer_group, processed_at) VALUES (?, ?, ?)")
                    .params(eventId, consumerGroup, LocalDateTime.ofInstant(now, ZoneOffset.UTC))
                    .update();
            return true;
        } catch (DuplicateKeyException ex) {
            return false;
        }
    }

    public int deleteBefore(Instant before) {
        return jdbcClient.sql("DELETE FROM processed_events WHERE processed_at < ?")
                .param(LocalDateTime.ofInstant(before, ZoneOffset.UTC))
                .update();
    }
}
