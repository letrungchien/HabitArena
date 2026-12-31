package com.habitarena.challenge.scheduler;

import com.habitarena.challenge.service.ChallengeService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Chuyển thử thách sang ACTIVE khi tới ngày bắt đầu và COMPLETED khi qua ngày kết thúc, theo múi giờ của host. */
@Component
public class ChallengeStatusJob {

    private final ChallengeService challengeService;

    public ChallengeStatusJob(ChallengeService challengeService) {
        this.challengeService = challengeService;
    }

    @Scheduled(cron = "${habitarena.challenge.status-cron}", zone = "UTC")
    public void updateStatuses() {
        challengeService.updateStatuses();
    }
}
