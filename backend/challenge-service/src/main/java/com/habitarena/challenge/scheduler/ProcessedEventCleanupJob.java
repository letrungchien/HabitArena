package com.habitarena.challenge.scheduler;

import com.habitarena.challenge.service.XpService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Dọn processed_events mỗi ngày để bảng không phình mãi (ADR-0002). */
@Component
public class ProcessedEventCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(ProcessedEventCleanupJob.class);

    private final XpService xpService;

    public ProcessedEventCleanupJob(XpService xpService) {
        this.xpService = xpService;
    }

    @Scheduled(cron = "${habitarena.processed-events.cleanup-cron}", zone = "UTC")
    public void deleteOldProcessedEvents() {
        int deleted = xpService.deleteOldProcessedEvents();
        if (deleted > 0) {
            log.info("Deleted {} old processed event(s)", deleted);
        }
    }
}
