package com.habitarena.challenge.repository;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations.TypedTuple;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

/**
 * Bảng xếp hạng trong Redis (ADR-0003): Sorted Set leaderboard:challenge:{id}, member = userId, score = tổng XP.
 *
 * Mỗi lần ghi gồm ba bước: đọc version, đọc điểm từ MySQL, rồi ghi kèm version đó. Script chỉ ghi khi version
 * chưa đổi, nên điểm đọc từ trước không thể đè lên điểm mới hơn mà luồng khác vừa ghi. Script Lua chạy trọn vẹn
 * trong Redis nên không ai đọc được bảng ghi dở.
 */
@Repository
public class LeaderboardStore {

    /** Chỉ cần sống lâu hơn một lần ghi; hết hạn để không để lại key thừa của thử thách đã xong. */
    private static final String VERSION_TTL_SECONDS = "86400";

    private static final String CHECK_AND_BUMP_VERSION = """
            if (redis.call('GET', KEYS[2]) or '0') ~= ARGV[1] then return -1 end
            redis.call('INCR', KEYS[2])
            redis.call('EXPIRE', KEYS[2], ARGV[2])
            """;

    /** Chưa có bảng thì không tạo bảng chỉ có một người, để lần đọc kế tiếp dựng lại đủ từ MySQL. */
    private static final RedisScript<Long> UPDATE_MEMBER = RedisScript.of(CHECK_AND_BUMP_VERSION + """
            if redis.call('EXISTS', KEYS[1]) == 1 then redis.call('ZADD', KEYS[1], ARGV[4], ARGV[3]) end
            return 0
            """, Long.class);

    /** Ghi đè cả bảng, trả về số thành viên thiếu, thừa hoặc sai điểm trước khi ghi. */
    private static final RedisScript<Long> REPLACE = RedisScript.of(CHECK_AND_BUMP_VERSION + """
            local old = {}
            local current = redis.call('ZRANGE', KEYS[1], 0, -1, 'WITHSCORES')
            for i = 1, #current, 2 do old[current[i]] = tonumber(current[i + 1]) end
            redis.call('DEL', KEYS[1])
            local mismatches = 0
            for i = 3, #ARGV, 2 do
              if old[ARGV[i]] ~= tonumber(ARGV[i + 1]) then mismatches = mismatches + 1 end
              old[ARGV[i]] = nil
              redis.call('ZADD', KEYS[1], ARGV[i + 1], ARGV[i])
            end
            for _ in pairs(old) do mismatches = mismatches + 1 end
            return mismatches
            """, Long.class);

    private final StringRedisTemplate redis;

    public LeaderboardStore(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public String version(long challengeId) {
        String version = redis.opsForValue().get(versionKey(challengeId));
        return version == null ? "0" : version;
    }

    /** Trả về false nếu bảng đã được ghi sau khi đọc version: phải đọc lại điểm rồi thử lại. */
    public boolean updateMember(long challengeId, MemberScore score, String version) {
        return redis.execute(UPDATE_MEMBER, keys(challengeId), version, VERSION_TTL_SECONDS,
                String.valueOf(score.userId()), String.valueOf(score.totalXp())) >= 0;
    }

    /** Trả về số dòng lệch đã sửa, hoặc rỗng nếu bảng đã được ghi sau khi đọc version. */
    public OptionalInt replace(long challengeId, List<MemberScore> scores, String version) {
        List<String> args = new ArrayList<>(List.of(version, VERSION_TTL_SECONDS));
        for (MemberScore score : scores) {
            args.add(String.valueOf(score.userId()));
            args.add(String.valueOf(score.totalXp()));
        }
        int mismatches = redis.execute(REPLACE, keys(challengeId), args.toArray()).intValue();
        return mismatches < 0 ? OptionalInt.empty() : OptionalInt.of(mismatches);
    }

    /** Các dòng đầu bảng, điểm cao trước; bằng điểm thì userId xếp giảm dần theo chuỗi. Rỗng khi chưa có bảng. */
    public List<MemberScore> top(long challengeId, int limit) {
        Set<TypedTuple<String>> tuples = redis.opsForZSet().reverseRangeWithScores(key(challengeId), 0, limit - 1L);
        return tuples == null ? List.of() : tuples.stream()
                .map(tuple -> new MemberScore(Long.parseLong(tuple.getValue()), tuple.getScore().longValue()))
                .toList();
    }

    public Optional<MemberScore> find(long challengeId, long userId) {
        Double score = redis.opsForZSet().score(key(challengeId), String.valueOf(userId));
        return Optional.ofNullable(score).map(value -> new MemberScore(userId, value.longValue()));
    }

    public long countAbove(long challengeId, long totalXp) {
        return redis.opsForZSet().count(key(challengeId), totalXp + 1.0, Double.POSITIVE_INFINITY);
    }

    private static List<String> keys(long challengeId) {
        return List.of(key(challengeId), versionKey(challengeId));
    }

    private static String key(long challengeId) {
        return "leaderboard:challenge:" + challengeId;
    }

    private static String versionKey(long challengeId) {
        return key(challengeId) + ":version";
    }
}
