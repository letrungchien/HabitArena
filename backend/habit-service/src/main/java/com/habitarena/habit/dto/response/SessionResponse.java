package com.habitarena.habit.dto.response;

import com.habitarena.habit.entity.HabitSession;
import com.habitarena.habit.entity.SessionStatus;

import java.time.Instant;

/**
 * Phiên bấm giờ trả cho client (openapi: Session).
 *
 * @param accumulatedSec tổng giây đã chốt, không gồm đoạn đang chạy
 * @param elapsedSec     tổng giây thực tại serverTimeUtc; client đếm tiếp từ đây khi RUNNING
 */
public record SessionResponse(
        Long id,
        Long habitId,
        SessionStatus status,
        Instant startedAt,
        Instant lastResumedAt,
        Instant endedAt,
        int accumulatedSec,
        int elapsedSec,
        Instant expiresAt,
        Instant serverTimeUtc
) {

    public static SessionResponse from(HabitSession session, Instant now) {
        return new SessionResponse(session.getId(), session.getHabitId(), session.getStatus(),
                session.getStartedAt(), session.getLastResumedAt(), session.getEndedAt(),
                session.getAccumulatedSec(), session.elapsedSec(now), session.getExpiresAt(), now);
    }
}
