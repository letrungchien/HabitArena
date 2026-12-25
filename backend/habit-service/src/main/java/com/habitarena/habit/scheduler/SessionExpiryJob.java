package com.habitarena.habit.scheduler;

import com.habitarena.habit.service.SessionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Đóng các phiên bị bỏ quên quá expiresAt (US-05.5). Chạy trùng trên nhiều máy cũng không sai kết quả. */
@Component
public class SessionExpiryJob {

    private static final Logger log = LoggerFactory.getLogger(SessionExpiryJob.class);

    private final SessionService sessionService;

    public SessionExpiryJob(SessionService sessionService) {
        this.sessionService = sessionService;
    }

    @Scheduled(cron = "${habitarena.session.expiry-cron}")
    public void expireOverdueSessions() {
        int expired = sessionService.expireOverdue();
        if (expired > 0) {
            log.info("Expired {} overdue session(s)", expired);
        }
    }
}
