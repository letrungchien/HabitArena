package com.habitarena.challenge.entity;

import java.time.Instant;
import java.time.LocalDate;

/** Một dòng của bảng notifications. */
public record Notification(Long id, Long userId, NotificationType type, Long refId, LocalDate localDate,
                           String title, String message, boolean read, Instant createdAt) {
}
