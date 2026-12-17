package com.habitarena.auth.service;

import com.habitarena.auth.exception.BusinessException;
import com.habitarena.auth.exception.ErrorCode;
import org.springframework.util.StringUtils;

import java.time.ZoneId;
import java.util.Map;
import java.util.Set;

/**
 * Kiểm tra múi giờ IANA (US-03.2, openapi UpdateProfileRequest.timezoneIana).
 * Chỉ nhận mã có trong IANA tz database như {@code Asia/Ho_Chi_Minh}, {@code Asia/Tokyo}.
 * Không nhận dạng lệch giờ tự do như {@code GMT+7}, {@code +07:00} (ZoneId.of vẫn chấp nhận
 * những dạng này nên phải so với danh sách mã chuẩn).
 */
public final class Timezones {

    /** Tên cũ còn được vài trình duyệt trả về; lưu theo tên chuẩn để cả hệ thống thống nhất. */
    private static final Map<String, String> ALIASES = Map.of("Asia/Saigon", "Asia/Ho_Chi_Minh");

    private static final Set<String> AVAILABLE = ZoneId.getAvailableZoneIds();

    private Timezones() {
    }

    /**
     * Trả mã múi giờ chuẩn để lưu DB.
     *
     * @throws BusinessException INVALID_TIMEZONE nếu trống hoặc không phải mã IANA hợp lệ
     */
    public static String requireValid(String timezoneIana) {
        if (!StringUtils.hasText(timezoneIana)) {
            throw new BusinessException(ErrorCode.INVALID_TIMEZONE);
        }
        String value = timezoneIana.trim();
        String canonical = ALIASES.getOrDefault(value, value);
        if (!AVAILABLE.contains(canonical)) {
            throw new BusinessException(ErrorCode.INVALID_TIMEZONE);
        }
        return canonical;
    }
}
