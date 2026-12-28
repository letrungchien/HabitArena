package com.habitarena.habit.scheduler;

import com.habitarena.habit.client.AuthUserClient;
import com.habitarena.habit.client.AuthUserClient.ReminderCandidate;
import com.habitarena.habit.service.StreakReminderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

/**
 * Nhắc giữ chuỗi vào giờ người dùng đã chọn (US-09.2). Chạy mỗi 30 phút để đúng cả với múi giờ lệch nửa giờ;
 * mỗi giờ nhắc vì vậy được quét hai lần, lần sau bù cho lần trước nếu lỗi.
 */
@Component
public class StreakReminderJob {

    private static final Logger log = LoggerFactory.getLogger(StreakReminderJob.class);

    private final AuthUserClient authUserClient;
    private final StreakReminderService reminderService;
    private final Clock clock;

    public StreakReminderJob(AuthUserClient authUserClient, StreakReminderService reminderService, Clock clock) {
        this.authUserClient = authUserClient;
        this.reminderService = reminderService;
        this.clock = clock;
    }

    @Scheduled(cron = "${habitarena.reminder.cron}", zone = "UTC")
    public void remindStreaksAtRisk() {
        Instant now = clock.instant();
        List<ReminderCandidate> candidates;
        try {
            candidates = authUserClient.findReminderCandidates(now);
        } catch (RestClientException ex) {
            log.warn("Streak reminder skipped, auth-service unavailable: {}", ex.getMessage());
            return;
        }
        int created = 0;
        for (ReminderCandidate candidate : candidates) {
            try {
                created += reminderService.remind(candidate.userId(), ZoneId.of(candidate.timezoneIana()), now);
            } catch (RuntimeException ex) {
                // Lỗi của một người không được chặn những người còn lại
                log.error("Streak reminder failed for user {}", candidate.userId(), ex);
            }
        }
        if (created > 0) {
            log.info("Created {} streak reminder(s) for {} candidate(s)", created, candidates.size());
        }
    }
}
