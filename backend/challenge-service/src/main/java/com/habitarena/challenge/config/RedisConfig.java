package com.habitarena.challenge.config;

import io.lettuce.core.ClientOptions;
import org.springframework.boot.autoconfigure.data.redis.LettuceClientOptionsBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Redis chỉ là bản đọc nhanh của bảng xếp hạng (ADR-0003), MySQL luôn là nguồn chuẩn. */
@Configuration
public class RedisConfig {

    /** Mất kết nối Redis thì báo lỗi ngay để đọc MySQL, thay vì xếp hàng lệnh chờ tới hết timeout. */
    @Bean
    LettuceClientOptionsBuilderCustomizer rejectCommandsWhileDisconnected() {
        return options -> options.disconnectedBehavior(ClientOptions.DisconnectedBehavior.REJECT_COMMANDS);
    }
}
