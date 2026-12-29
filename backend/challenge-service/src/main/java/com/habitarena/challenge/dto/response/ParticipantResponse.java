package com.habitarena.challenge.dto.response;

import com.habitarena.challenge.entity.ParticipantRole;
import com.habitarena.challenge.entity.ParticipantStatus;

import java.time.Instant;

/**
 * Thành viên và tiến độ trong thử thách (openapi.yaml: Participant).
 *
 * @param linkedHabitId chỉ chính người đó và host thấy, null với người khác
 * @param checkInDays   số ngày có check-in được cộng XP trong thử thách
 */
public record ParticipantResponse(Long userId, String displayName, String avatarUrl, ParticipantRole roleInChallenge,
                                  ParticipantStatus status, Long linkedHabitId, Instant joinedAt, Instant leftAt,
                                  long totalXp, int checkInDays) {
}
