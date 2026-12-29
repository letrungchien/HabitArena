package com.habitarena.challenge.event;

import com.habitarena.challenge.config.CorrelationIdFilter;
import com.habitarena.challenge.service.LeaderboardService;
import com.habitarena.challenge.service.XpService;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

/** Nhận event check-in để cộng XP rồi cập nhật bảng xếp hạng. Offset chỉ được commit sau khi cả hai đã xong. */
@Component
public class CheckInCompletedListener {

    public static final String GROUP_ID = "challenge-xp";

    private static final int MAX_EVENT_ID_LENGTH = 64;

    private final XpService xpService;
    private final LeaderboardService leaderboardService;

    public CheckInCompletedListener(XpService xpService, LeaderboardService leaderboardService) {
        this.xpService = xpService;
        this.leaderboardService = leaderboardService;
    }

    @KafkaListener(id = GROUP_ID, topics = CheckInCompleted.TOPIC)
    public void onCheckInCompleted(EventEnvelope<CheckInCompleted> event,
                                   @Header(name = CorrelationIdFilter.HEADER, required = false) String correlationId) {
        requireValid(event);
        if (correlationId != null) {
            MDC.put(CorrelationIdFilter.MDC_KEY, correlationId);
        }
        try {
            xpService.awardCheckIn(event.eventId(), GROUP_ID, event.payload());
            leaderboardService.refreshAfterEvent(event.eventId(), event.payload().userId());
        } finally {
            MDC.remove(CorrelationIdFilter.MDC_KEY);
        }
    }

    /** Những giá trị mà database chắc chắn từ chối: nếu để lỗi ở đó thì message bị thử lại mãi và chặn partition. */
    private static void requireValid(EventEnvelope<CheckInCompleted> event) {
        CheckInCompleted checkIn = event.payload();
        if (event.eventId() == null || event.eventId().isBlank() || event.eventId().length() > MAX_EVENT_ID_LENGTH
                || checkIn == null || checkIn.userId() == null || checkIn.habitId() == null
                || checkIn.localDate() == null || checkIn.baseXp() <= 0 || checkIn.streakBonusXp() < 0) {
            throw new InvalidEventException("Invalid CheckInCompleted event " + event.eventId());
        }
    }
}
