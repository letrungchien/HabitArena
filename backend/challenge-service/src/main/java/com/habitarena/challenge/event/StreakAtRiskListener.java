package com.habitarena.challenge.event;

import com.habitarena.challenge.service.NotificationService;
import com.habitarena.challenge.service.RealtimePublisher;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.time.DateTimeException;
import java.time.ZoneId;

/** Nhận event nhắc giữ chuỗi, lưu thành thông báo rồi đẩy cho người dùng nếu đang online (US-09.2). */
@Component
public class StreakAtRiskListener {

    public static final String GROUP_ID = "challenge-notification";

    private final NotificationService notificationService;
    private final RealtimePublisher realtimePublisher;

    public StreakAtRiskListener(NotificationService notificationService, RealtimePublisher realtimePublisher) {
        this.notificationService = notificationService;
        this.realtimePublisher = realtimePublisher;
    }

    @KafkaListener(id = GROUP_ID, topics = StreakAtRiskReminder.TOPIC)
    public void onStreakAtRisk(EventEnvelope<StreakAtRiskReminder> event) {
        requireValid(event);
        notificationService.createStreakReminder(event.eventId(), GROUP_ID, event.payload())
                .ifPresent(realtimePublisher::publishNotification);
    }

    private static void requireValid(EventEnvelope<StreakAtRiskReminder> event) {
        StreakAtRiskReminder reminder = event.payload();
        if (!event.hasValidId() || reminder == null || reminder.userId() == null || reminder.habitId() == null
                || reminder.localDate() == null || !isTimezone(reminder.timezoneIana())) {
            throw new InvalidEventException("Invalid StreakAtRiskReminder event " + event.eventId());
        }
    }

    private static boolean isTimezone(String timezoneIana) {
        try {
            return timezoneIana != null && ZoneId.of(timezoneIana) != null;
        } catch (DateTimeException ex) {
            return false;
        }
    }
}
