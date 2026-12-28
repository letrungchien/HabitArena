package com.habitarena.challenge.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Bật @Scheduled cho các job trong package scheduler. Lịch chạy đặt trong application.yml. */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
