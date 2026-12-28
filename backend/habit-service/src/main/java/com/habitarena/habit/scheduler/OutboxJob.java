package com.habitarena.habit.scheduler;

import com.habitarena.habit.event.OutboxRelay;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Gửi event đang chờ lên Kafka mỗi giây và dọn event cũ mỗi ngày. Lần chạy sau chờ lần trước xong. */
@Component
public class OutboxJob {

    private static final Logger log = LoggerFactory.getLogger(OutboxJob.class);

    private final OutboxRelay relay;

    public OutboxJob(OutboxRelay relay) {
        this.relay = relay;
    }

    @Scheduled(cron = "${habitarena.outbox.relay-cron}")
    public void publishPending() {
        int published = relay.publishPending();
        if (published > 0) {
            log.info("Published {} outbox event(s)", published);
        }
    }

    @Scheduled(cron = "${habitarena.outbox.cleanup-cron}", zone = "UTC")
    public void deleteOldPublished() {
        int deleted = relay.deleteOldPublished();
        if (deleted > 0) {
            log.info("Deleted {} old outbox event(s)", deleted);
        }
    }
}
