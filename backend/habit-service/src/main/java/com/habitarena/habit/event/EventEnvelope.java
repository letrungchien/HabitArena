package com.habitarena.habit.event;

import java.time.Instant;

/**
 * Khung JSON chung của mọi message Kafka (API contract phần II mục 2.1).
 *
 * @param eventId khoá để consumer bỏ qua message trùng
 */
public record EventEnvelope<T>(String eventId, String eventType, String payloadVersion, Instant occurredAtUtc,
                               T payload) {

    public static <T> EventEnvelope<T> of(EventType type, String eventId, Instant occurredAtUtc, T payload) {
        return new EventEnvelope<>(eventId, type.eventName(), type.payloadVersion(), occurredAtUtc, payload);
    }
}
