package com.habitarena.challenge.event;

import com.habitarena.challenge.config.CorrelationIdFilter;
import com.habitarena.challenge.service.LeaderboardService;
import com.habitarena.challenge.service.RealtimePublisher;
import com.habitarena.challenge.service.UserSummaryService;
import com.habitarena.challenge.service.XpService;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Nhận event check-in để cộng XP, cập nhật bảng xếp hạng rồi đẩy lên các trình duyệt đang mở. Offset chỉ được commit
 * sau khi xong hết. Event giao lặp vẫn cập nhật lại bảng xếp hạng nhưng không đẩy lần hai.
 */
@Component
public class CheckInCompletedListener {

    public static final String GROUP_ID = "challenge-xp";


    private final XpService xpService;
    private final LeaderboardService leaderboardService;
    private final UserSummaryService userSummaryService;
    private final RealtimePublisher realtimePublisher;

    public CheckInCompletedListener(XpService xpService, LeaderboardService leaderboardService,
                                    UserSummaryService userSummaryService, RealtimePublisher realtimePublisher) {
        this.xpService = xpService;
        this.leaderboardService = leaderboardService;
        this.userSummaryService = userSummaryService;
        this.realtimePublisher = realtimePublisher;
    }

    @KafkaListener(id = GROUP_ID, topics = CheckInCompleted.TOPIC)
    public void onCheckInCompleted(EventEnvelope<CheckInCompleted> event,
                                   @Header(name = CorrelationIdFilter.HEADER, required = false) String correlationId) {
        requireValid(event);
        if (correlationId != null) {
            MDC.put(CorrelationIdFilter.MDC_KEY, correlationId);
        }
        try {
            long userId = event.payload().userId();
            // Hỏi tên trước để không gọi auth-service trong lúc transaction đang mở
            CheckInCompleted checkIn = event.payload().withDisplayName(
                    userSummaryService.findAll(List.of(userId)).get(userId).displayName());
            XpService.Award award = xpService.awardCheckIn(event.eventId(), GROUP_ID, checkIn);
            leaderboardService.refreshAfterEvent(event.eventId(), userId);
            realtimePublisher.publishCheckIn(award, checkIn);
        } finally {
            MDC.remove(CorrelationIdFilter.MDC_KEY);
        }
    }

    /** Những giá trị mà database chắc chắn từ chối: nếu để lỗi ở đó thì message bị thử lại mãi và chặn partition. */
    private static void requireValid(EventEnvelope<CheckInCompleted> event) {
        CheckInCompleted checkIn = event.payload();
        if (!event.hasValidId() || checkIn == null || checkIn.checkInId() == null || checkIn.userId() == null
                || checkIn.habitId() == null
                || checkIn.localDate() == null || checkIn.baseXp() <= 0 || checkIn.streakBonusXp() < 0) {
            throw new InvalidEventException("Invalid CheckInCompleted event " + event.eventId());
        }
    }
}
