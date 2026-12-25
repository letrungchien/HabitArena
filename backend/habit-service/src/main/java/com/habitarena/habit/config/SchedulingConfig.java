package com.habitarena.habit.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Bật @Scheduled cho các job trong package scheduler. Lịch chạy đặt trong application.yml. */
@Configuration
@EnableScheduling
@EnableConfigurationProperties(SessionProperties.class)
public class SchedulingConfig {
}
