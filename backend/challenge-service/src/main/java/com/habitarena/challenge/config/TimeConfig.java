package com.habitarena.challenge.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Nguồn thời gian dùng chung. Server luôn làm việc theo UTC (T003 mục 9.2);
 * ngày địa phương (local_date) được quy đổi theo múi giờ IANA của người dùng.
 * Inject {@link Clock} thay vì gọi Instant.now() trực tiếp để test được mốc nửa đêm (TC-07).
 */
@Configuration
public class TimeConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
