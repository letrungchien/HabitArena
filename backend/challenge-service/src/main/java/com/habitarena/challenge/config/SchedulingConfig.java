package com.habitarena.challenge.config;

import org.springframework.boot.task.ThreadPoolTaskSchedulerBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/** Bật @Scheduled cho các job trong package scheduler. Lịch chạy đặt trong application.yml. */
@Configuration
@EnableScheduling
public class SchedulingConfig {

    /**
     * WebSocket cũng tạo một TaskScheduler nên Spring Boot không tự tạo cái này nữa. Thiếu nó thì các job chạy chung
     * luồng với heartbeat của WebSocket.
     */
    @Bean
    ThreadPoolTaskScheduler taskScheduler(ThreadPoolTaskSchedulerBuilder builder) {
        return builder.build();
    }
}
