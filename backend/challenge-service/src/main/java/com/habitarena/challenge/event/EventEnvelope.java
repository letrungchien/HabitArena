package com.habitarena.challenge.event;

import java.time.Instant;

/**
 * Khung JSON chung của mọi message Kafka (API contract phần II mục 2.1). Trường lạ được bỏ qua để producer
 * thêm trường mới mà không làm hỏng consumer.
 *
 * @param eventId khoá để bỏ qua message trùng
 */
public record EventEnvelope<T>(String eventId, String eventType, String payloadVersion, Instant occurredAtUtc,
                               T payload) {
}
