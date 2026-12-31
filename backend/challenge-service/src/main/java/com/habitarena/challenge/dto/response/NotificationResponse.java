package com.habitarena.challenge.dto.response;

import com.habitarena.challenge.entity.Notification;
import com.habitarena.challenge.entity.NotificationType;

import java.time.Instant;
import java.time.LocalDate;

/** Thông báo trả qua REST và WebSocket (openapi.yaml: Notification). */
public record NotificationResponse(Long id, NotificationType type, Long refId, LocalDate localDate, String title,
                                   String message, boolean read, Instant createdAt) {

    public static NotificationResponse of(Notification notification) {
        return new NotificationResponse(notification.id(), notification.type(), notification.refId(),
                notification.localDate(), notification.title(), notification.message(), notification.read(),
                notification.createdAt());
    }
}
