package com.habitarena.challenge.entity;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Một dòng của bảng challenges.
 *
 * @param status   trạng thái đã lưu, có thể trễ vài phút so với lịch; dùng {@link #statusAt}
 * @param timezone múi giờ của host lúc tạo, quyết định lúc nào thử thách sang ngày mới
 */
public record Challenge(Long id, Long hostUserId, String title, String description, String inviteCode,
                        String targetRule, LocalDate startDate, LocalDate endDate, ZoneId timezone,
                        ChallengeStatus status, Instant createdAt) {

    public ChallengeStatus statusAt(Instant now) {
        return status.isClosed() ? status : statusOn(startDate, endDate, LocalDate.ofInstant(now, timezone));
    }

    public static ChallengeStatus statusOn(LocalDate startDate, LocalDate endDate, LocalDate today) {
        if (today.isBefore(startDate)) {
            return ChallengeStatus.UPCOMING;
        }
        return today.isAfter(endDate) ? ChallengeStatus.COMPLETED : ChallengeStatus.ACTIVE;
    }
}
