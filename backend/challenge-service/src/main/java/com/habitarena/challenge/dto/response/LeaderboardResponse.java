package com.habitarena.challenge.dto.response;

import java.time.Instant;
import java.util.List;

/**
 * Bảng xếp hạng thử thách (openapi.yaml: Leaderboard).
 *
 * @param me dòng của người đang xem kể cả ngoài top, null nếu họ không còn trên bảng (đã rời thử thách)
 */
public record LeaderboardResponse(Long challengeId, Source source, List<LeaderboardEntry> entries,
                                  LeaderboardEntry me, Instant generatedAtUtc) {

    public enum Source {
        REDIS, MYSQL_FALLBACK
    }
}
