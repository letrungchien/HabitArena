package com.habitarena.challenge.scheduler;

import com.habitarena.challenge.service.LeaderboardService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Đối soát định kỳ bảng xếp hạng Redis với xp_ledger (US-08.3). */
@Component
public class LeaderboardReconcileJob {

    private final LeaderboardService leaderboardService;

    public LeaderboardReconcileJob(LeaderboardService leaderboardService) {
        this.leaderboardService = leaderboardService;
    }

    @Scheduled(cron = "${habitarena.leaderboard.reconcile-cron}", zone = "UTC")
    public void reconcile() {
        leaderboardService.reconcileActiveChallenges();
    }
}
