package com.habitarena.challenge.service;

import com.habitarena.challenge.client.AuthUserClient.UserSummary;
import com.habitarena.challenge.dto.response.LeaderboardEntry;
import com.habitarena.challenge.dto.response.LeaderboardResponse;
import com.habitarena.challenge.dto.response.LeaderboardResponse.Source;
import com.habitarena.challenge.dto.response.ReconcileResult;
import com.habitarena.challenge.exception.BusinessException;
import com.habitarena.challenge.exception.ErrorCode;
import com.habitarena.challenge.exception.ResourceNotFoundException;
import com.habitarena.challenge.repository.LeaderboardRepository;
import com.habitarena.challenge.repository.LeaderboardRepository.Viewer;
import com.habitarena.challenge.repository.LeaderboardStore;
import com.habitarena.challenge.repository.MemberScore;
import com.habitarena.challenge.security.AccessGuard;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Bảng xếp hạng thử thách (US-08.2, US-08.3, ADR-0003): đọc từ Redis, MySQL là nguồn chuẩn.
 *
 * Điểm ghi vào Redis luôn là tổng đọc lại từ xp_ledger chứ không cộng dồn, nên gọi lặp bao nhiêu lần cũng không
 * cộng trùng. Không đặt @Transactional ở lớp này: mỗi lần đọc MySQL phải thấy dữ liệu mới nhất đã commit sau khi
 * đọc version của Redis. Nơi gọi các hàm refresh hoặc reconcile cũng phải commit xong trước khi gọi.
 */
@Service
public class LeaderboardService {

    private static final Logger log = LoggerFactory.getLogger(LeaderboardService.class);
    private static final int MAX_WRITE_ATTEMPTS = 10;
    private static final long NO_VIEWER = -1;

    /** Cùng thứ tự với ZREVRANGE để hai nguồn trả kết quả giống nhau. */
    private static final Comparator<MemberScore> BOARD_ORDER = Comparator.comparingLong(MemberScore::totalXp)
            .thenComparing(score -> String.valueOf(score.userId())).reversed();

    private final LeaderboardRepository repository;
    private final LeaderboardStore store;
    private final UserSummaryService userSummaryService;
    private final AccessGuard accessGuard;
    private final Clock clock;

    /** Các bảng ghi Redis bị lỗi nên có thể đang cũ: phải dựng lại trước khi đọc. */
    private final Set<Long> stale = ConcurrentHashMap.newKeySet();

    public LeaderboardService(LeaderboardRepository repository, LeaderboardStore store,
                              UserSummaryService userSummaryService, AccessGuard accessGuard, Clock clock) {
        this.repository = repository;
        this.store = store;
        this.userSummaryService = userSummaryService;
        this.accessGuard = accessGuard;
        this.clock = clock;
    }

    /** Host và mọi người từng tham gia đều xem được, kể cả người đã rời. */
    public LeaderboardResponse getLeaderboard(long challengeId, int limit) {
        long userId = accessGuard.currentUserId();
        Viewer viewer = repository.findViewer(challengeId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thử thách."));
        if (!viewer.canView()) {
            throw new BusinessException(ErrorCode.NOT_CHALLENGE_MEMBER);
        }
        Board board = readBoard(challengeId, limit, userId, viewer.active());
        return toResponse(challengeId, board);
    }

    /** Các dòng đầu bảng để đẩy realtime, không gắn với người xem nào. */
    public List<LeaderboardEntry> top(long challengeId, int limit) {
        return toResponse(challengeId, readBoard(challengeId, limit, NO_VIEWER, false)).entries();
    }

    /**
     * Cập nhật điểm sau khi transaction cộng XP đã commit. Gọi cả khi event bị giao lại, để bù cho lần service
     * dừng giữa lúc commit MySQL và lúc ghi Redis.
     */
    public void refreshAfterEvent(String eventId, long userId) {
        repository.findChallengeIdsByEvent(eventId).forEach(challengeId -> refreshMember(challengeId, userId));
    }

    /** Đưa tổng XP mới nhất của một thành viên lên Redis. Redis lỗi thì không ném lỗi, lần đọc sau tự dựng lại. */
    public void refreshMember(long challengeId, long userId) {
        try {
            for (int attempt = 0; attempt < MAX_WRITE_ATTEMPTS; attempt++) {
                String version = store.version(challengeId);
                Optional<MemberScore> score = repository.findScore(challengeId, userId);
                if (score.isEmpty() || store.updateMember(challengeId, score.get(), version)) {
                    return;
                }
            }
            log.warn("Leaderboard {} is too busy to update user {}", challengeId, userId);
        } catch (DataAccessException ex) {
            log.warn("Could not update leaderboard {} in Redis: {}", challengeId, ex.getMessage());
        }
        stale.add(challengeId);
    }

    /**
     * Dựng lại bảng sau khi transaction tham gia hoặc rời đã commit, để người đã rời biến mất ngay (US-07.4).
     * Redis lỗi thì không ném lỗi, lần đọc sau tự dựng lại.
     */
    public void refreshMembers(long challengeId) {
        try {
            rebuild(challengeId);
        } catch (DataAccessException ex) {
            log.warn("Could not rebuild leaderboard {} in Redis: {}", challengeId, ex.getMessage());
            stale.add(challengeId);
        }
    }

    /** Admin đối soát một thử thách (US-08.3). Redis lỗi thì báo 503 vì chưa sửa được gì. */
    public ReconcileResult reconcile(long challengeId) {
        if (!repository.challengeExists(challengeId)) {
            throw new ResourceNotFoundException("Không tìm thấy thử thách.");
        }
        try {
            Rebuilt rebuilt = rebuild(challengeId);
            log.info("Reconciled leaderboard {}: {} member(s), {} mismatch(es) fixed", challengeId,
                    rebuilt.scores().size(), rebuilt.mismatches());
            return new ReconcileResult(challengeId, rebuilt.scores().size(), rebuilt.mismatches(), clock.instant());
        } catch (DataAccessException ex) {
            log.warn("Could not reconcile leaderboard {}: {}", challengeId, ex.getMessage());
            throw new BusinessException(ErrorCode.SERVICE_UNAVAILABLE);
        }
    }

    /** Đối soát mọi thử thách ACTIVE. Một thử thách lỗi thì dừng, vì Redis lỗi thì các thử thách sau cũng lỗi. */
    public void reconcileActiveChallenges() {
        List<Long> challengeIds = repository.findActiveChallengeIds();
        int mismatches = 0;
        for (Long challengeId : challengeIds) {
            try {
                mismatches += rebuild(challengeId).mismatches();
            } catch (DataAccessException ex) {
                log.warn("Stopped reconciling at leaderboard {}: {}", challengeId, ex.getMessage());
                return;
            }
        }
        log.info("Reconciled {} active leaderboard(s), {} mismatch(es) fixed", challengeIds.size(), mismatches);
    }

    /** Ghi đè cả bảng trong Redis bằng điểm từ MySQL. */
    private Rebuilt rebuild(long challengeId) {
        // Bỏ đánh dấu trước khi đọc MySQL: lần ghi lỗi xảy ra trong lúc dựng lại vẫn được đánh dấu lại
        boolean wasStale = stale.remove(challengeId);
        try {
            for (int attempt = 0; attempt < MAX_WRITE_ATTEMPTS; attempt++) {
                String version = store.version(challengeId);
                List<MemberScore> scores = repository.findScores(challengeId);
                OptionalInt mismatches = store.replace(challengeId, scores, version);
                if (mismatches.isPresent()) {
                    return new Rebuilt(scores, mismatches.getAsInt());
                }
            }
            throw new ConcurrencyFailureException("Leaderboard " + challengeId + " changed during every attempt");
        } catch (DataAccessException ex) {
            if (wasStale) {
                stale.add(challengeId);
            }
            throw ex;
        }
    }

    // ---------------------------------------------------------------- Đọc bảng

    private Board readBoard(long challengeId, int limit, long viewerId, boolean viewerOnBoard) {
        List<MemberScore> scores = null;
        try {
            if (!stale.contains(challengeId)) {
                Optional<Board> board = readRedis(challengeId, limit, viewerId, viewerOnBoard);
                if (board.isPresent()) {
                    return board.get();
                }
            }
            scores = rebuild(challengeId).scores();
        } catch (DataAccessException ex) {
            log.warn("Reading leaderboard {} from MySQL because Redis failed: {}", challengeId, ex.getMessage());
        }
        return fromScores(scores == null ? repository.findScores(challengeId) : scores, limit, viewerId);
    }

    /** Rỗng khi chưa có bảng, hoặc bảng thiếu chính người đang xem. */
    private Optional<Board> readRedis(long challengeId, int limit, long viewerId, boolean viewerOnBoard) {
        List<RankedScore> top = rank(store.top(challengeId, limit));
        if (top.isEmpty()) {
            return Optional.empty();
        }
        Optional<RankedScore> me = findIn(top, viewerId);
        if (me.isEmpty() && viewerOnBoard) {
            Optional<MemberScore> score = store.find(challengeId, viewerId);
            if (score.isEmpty()) {
                return Optional.empty();
            }
            me = Optional.of(new RankedScore(store.countAbove(challengeId, score.get().totalXp()) + 1, score.get()));
        }
        return Optional.of(new Board(Source.REDIS, top, me.orElse(null)));
    }

    private static Board fromScores(List<MemberScore> scores, int limit, long viewerId) {
        List<RankedScore> all = rank(scores.stream().sorted(BOARD_ORDER).toList());
        return new Board(Source.MYSQL_FALLBACK, all.stream().limit(limit).toList(),
                findIn(all, viewerId).orElse(null));
    }

    /** Bằng điểm thì cùng hạng: 1, 1, 3. */
    private static List<RankedScore> rank(List<MemberScore> sorted) {
        List<RankedScore> ranked = new ArrayList<>(sorted.size());
        for (int i = 0; i < sorted.size(); i++) {
            boolean tied = i > 0 && sorted.get(i).totalXp() == sorted.get(i - 1).totalXp();
            ranked.add(new RankedScore(tied ? ranked.get(i - 1).rank() : i + 1, sorted.get(i)));
        }
        return ranked;
    }

    private static Optional<RankedScore> findIn(List<RankedScore> scores, long userId) {
        return scores.stream().filter(ranked -> ranked.score().userId() == userId).findFirst();
    }

    private LeaderboardResponse toResponse(long challengeId, Board board) {
        List<Long> userIds = new ArrayList<>(board.top().stream().map(ranked -> ranked.score().userId()).toList());
        if (board.me() != null && !userIds.contains(board.me().score().userId())) {
            userIds.add(board.me().score().userId());
        }
        Map<Long, UserSummary> users = userSummaryService.findAll(userIds);
        Map<Long, Integer> streaks = repository.findStreaks(challengeId, userIds);
        return new LeaderboardResponse(challengeId, board.source(),
                board.top().stream().map(ranked -> toEntry(ranked, users, streaks)).toList(),
                board.me() == null ? null : toEntry(board.me(), users, streaks), clock.instant());
    }

    private static LeaderboardEntry toEntry(RankedScore ranked, Map<Long, UserSummary> users,
                                            Map<Long, Integer> streaks) {
        long userId = ranked.score().userId();
        UserSummary user = users.get(userId);
        return new LeaderboardEntry(ranked.rank(), userId, user.displayName(), user.avatarUrl(),
                ranked.score().totalXp(), streaks.get(userId));
    }

    private record RankedScore(long rank, MemberScore score) {
    }

    private record Board(Source source, List<RankedScore> top, RankedScore me) {
    }

    private record Rebuilt(List<MemberScore> scores, int mismatches) {
    }
}
