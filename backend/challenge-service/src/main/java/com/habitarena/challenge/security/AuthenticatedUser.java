package com.habitarena.challenge.security;

import java.time.ZoneId;

/**
 * Người dùng đã xác thực, lấy từ JWT. userId luôn lấy từ token, không tin dữ liệu client gửi.
 *
 * @param role     MEMBER | SYSTEM_ADMIN
 * @param timezone múi giờ IANA của người dùng (claim tz, ADR-0004), dùng để tính "hôm nay"
 */
public record AuthenticatedUser(Long userId, String email, String role, ZoneId timezone) {
}
