package com.habitarena.challenge.dto.response;

import com.habitarena.challenge.entity.ChallengeStatus;
import com.habitarena.challenge.entity.ParticipantRole;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Thử thách theo góc nhìn của người đang đăng nhập (openapi.yaml: Challenge).
 *
 * @param inviteCode       chỉ host thấy, null với người khác
 * @param participantCount số thành viên đang tham gia, gồm cả host
 */
public record ChallengeResponse(Long id, Long hostUserId, String hostDisplayName, String title, String description,
                                String inviteCode, String targetRule, LocalDate startDate, LocalDate endDate,
                                ChallengeStatus status, int participantCount, ParticipantRole myRole,
                                Long myLinkedHabitId, Instant createdAt) {
}
