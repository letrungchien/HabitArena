package com.habitarena.habit.entity;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Quy tắc tính ngày địa phương (ADR-0004), dùng chung cho lịch hôm nay, check-in, streak và nhắc chuỗi.
 * Ngày mới bắt đầu lúc 00:00 theo múi giờ IANA của người dùng, không theo giờ máy chủ.
 * Giờ mùa hè do {@link ZoneId} xử lý nên không được tự cộng trừ độ lệch giờ.
 */
public final class LocalDateResolver {

    private LocalDateResolver() {
    }

    public static LocalDate resolve(Instant instant, ZoneId timezone) {
        return LocalDate.ofInstant(instant, timezone);
    }
}
