package com.habitarena.challenge.service;

import com.habitarena.challenge.event.CheckInCompleted;
import com.habitarena.challenge.entity.Notification;
import com.habitarena.challenge.repository.LeaderboardRepository;
import com.habitarena.challenge.repository.ProcessedEventRepository;
import com.habitarena.challenge.repository.XpLedgerRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.util.List;

/** Cộng XP từ event check-in, mỗi event chỉ có tác dụng một lần dù Kafka giao lặp (US-08.1, ADR-0002). */
@Service
public class XpService {

    private static final Logger log = LoggerFactory.getLogger(XpService.class);
    private static final Duration PROCESSED_EVENT_RETENTION = Duration.ofDays(30);

    private final ProcessedEventRepository processedEventRepository;
    private final XpLedgerRepository xpLedgerRepository;
    private final LeaderboardRepository leaderboardRepository;
    private final NotificationService notificationService;
    private final Clock clock;

    public XpService(ProcessedEventRepository processedEventRepository, XpLedgerRepository xpLedgerRepository,
                     LeaderboardRepository leaderboardRepository, NotificationService notificationService,
                     Clock clock) {
        this.processedEventRepository = processedEventRepository;
        this.xpLedgerRepository = xpLedgerRepository;
        this.leaderboardRepository = leaderboardRepository;
        this.notificationService = notificationService;
        this.clock = clock;
    }

    /**
     * Lỗi giữa chừng thì processed_events, xp_ledger và notifications cùng rollback, nên lần giao lại vẫn cộng đủ.
     * Trả về những gì vừa được ghi để đẩy realtime, rỗng khi event bị giao lặp.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Award awardCheckIn(String eventId, String consumerGroup, CheckInCompleted checkIn) {
        if (!processedEventRepository.markProcessed(eventId, consumerGroup, clock.instant())) {
            log.info("Skipped duplicate event {}", eventId);
            return Award.NONE;
        }
        int challenges = xpLedgerRepository.addCheckInXp(eventId, checkIn, clock.instant());
        xpLedgerRepository.updateStreaks(eventId, checkIn.currentStreak());
        log.info("Event {}: user {} earned {} XP in {} challenge(s)", eventId, checkIn.userId(),
                checkIn.baseXp() + checkIn.streakBonusXp(), challenges);
        if (challenges == 0) {
            return Award.NONE;
        }
        return new Award(leaderboardRepository.findChallengeIdsByEvent(eventId),
                notificationService.createCheckInNotifications(eventId, checkIn));
    }

    /** Kafka chỉ giữ message 7 ngày nên event quá 30 ngày không thể được giao lại. */
    @Transactional
    public int deleteOldProcessedEvents() {
        return processedEventRepository.deleteBefore(clock.instant().minus(PROCESSED_EVENT_RETENTION));
    }

    /**
     * @param challengeIds  các thử thách vừa được cộng XP
     * @param notifications thông báo vừa tạo cho các thành viên khác
     */
    public record Award(List<Long> challengeIds, List<Notification> notifications) {

        static final Award NONE = new Award(List.of(), List.of());
    }
}
