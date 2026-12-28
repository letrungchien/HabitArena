package com.habitarena.habit.entity;

/** NEW: chờ gửi, PUBLISHED: Kafka đã nhận, FAILED: quá số lần thử, cần xem thủ công. */
public enum OutboxStatus {
    NEW, PUBLISHED, FAILED
}
