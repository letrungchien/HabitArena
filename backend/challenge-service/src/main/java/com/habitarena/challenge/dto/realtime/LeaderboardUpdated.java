package com.habitarena.challenge.dto.realtime;

import com.habitarena.challenge.dto.response.LeaderboardEntry;

import java.util.List;

/** @param top tối đa 20 dòng đầu bảng sau khi cộng XP */
public record LeaderboardUpdated(long challengeId, long changedUserId, int deltaXp, List<LeaderboardEntry> top) {
}
