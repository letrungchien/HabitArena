package com.habitarena.challenge.service;

import com.habitarena.challenge.event.CheckInCompleted;
import com.habitarena.challenge.repository.ProcessedEventRepository;
import com.habitarena.challenge.repository.XpLedgerRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;

/** Cộng XP từ event check-in, mỗi event chỉ có tác dụng một lần dù Kafka giao lặp (US-08.1, ADR-0002). */
@Service
public class XpService {

    private static final Logger log = LoggerFactory.getLogger(XpService.class);
    private static final Duration PROCESSED_EVENT_RETENTION = Duration.ofDays(30);

    private final ProcessedEventRepository processedEventRepository;
    private final XpLedgerRepository xpLedgerRepository;
    private final Clock clock;

    public XpService(ProcessedEventRepository processedEventRepository, XpLedgerRepository xpLedgerRepository,
                     Clock clock) {
        this.processedEventRepository = processedEventRepository;
        this.xpLedgerRepository = xpLedgerRepository;
        this.clock = clock;
    }

    /** Lỗi giữa chừng thì processed_events và xp_ledger cùng rollback, nên lần giao lại vẫn cộng đủ. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void awardCheckIn(String eventId, String consumerGroup, CheckInCompleted checkIn) {
        if (!processedEventRepository.markProcessed(eventId, consumerGroup, clock.instant())) {
            log.info("Skipped duplicate event {}", eventId);
            return;
        }
        int challenges = xpLedgerRepository.addCheckInXp(eventId, checkIn, clock.instant());
        xpLedgerRepository.updateStreaks(eventId, checkIn.currentStreak());
        log.info("Event {}: user {} earned {} XP in {} challenge(s)", eventId, checkIn.userId(),
                checkIn.baseXp() + checkIn.streakBonusXp(), challenges);
    }

    /** Kafka chỉ giữ message 7 ngày nên event quá 30 ngày không thể được giao lại. */
    @Transactional
    public int deleteOldProcessedEvents() {
        return processedEventRepository.deleteBefore(clock.instant().minus(PROCESSED_EVENT_RETENTION));
    }
}
