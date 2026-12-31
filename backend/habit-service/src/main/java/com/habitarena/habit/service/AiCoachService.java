package com.habitarena.habit.service;

import com.habitarena.habit.client.CoachModelClient;
import com.habitarena.habit.client.CoachStats;
import com.habitarena.habit.client.CoachSuggestion;
import com.habitarena.habit.config.AiProperties;
import com.habitarena.habit.dto.response.ConfirmRecommendationResponse;
import com.habitarena.habit.dto.response.HabitProgressResponse.DailyProgress;
import com.habitarena.habit.dto.response.RecommendationResponse;
import com.habitarena.habit.entity.AiRecommendation;
import com.habitarena.habit.entity.Habit;
import com.habitarena.habit.entity.HabitStatus;
import com.habitarena.habit.entity.LocalDateResolver;
import com.habitarena.habit.entity.RecommendationStatus;
import com.habitarena.habit.entity.Weekday;
import com.habitarena.habit.exception.BusinessException;
import com.habitarena.habit.exception.ErrorCode;
import com.habitarena.habit.exception.ResourceNotFoundException;
import com.habitarena.habit.repository.AiRecommendationRepository;
import com.habitarena.habit.repository.HabitCheckInRepository;
import com.habitarena.habit.repository.HabitRepository;
import com.habitarena.habit.repository.HabitSessionRepository;
import com.habitarena.habit.security.AccessGuard;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * AI Coach (US-10.1, US-10.2, ADR-0005). AI chỉ tạo ra đề xuất; thói quen chỉ đổi trong {@link #confirm}, do chính chủ
 * thói quen gọi.
 */
@Service
public class AiCoachService {

    private static final int WINDOW_DAYS = 7;
    private static final int MIN_DUE_DAYS = 3;

    private final AiRecommendationRepository recommendationRepository;
    private final HabitRepository habitRepository;
    private final HabitCheckInRepository checkInRepository;
    private final HabitSessionRepository sessionRepository;
    private final CheckInService checkInService;
    private final HabitService habitService;
    private final CoachModelClient modelClient;
    private final AiProperties properties;
    private final AccessGuard accessGuard;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public AiCoachService(AiRecommendationRepository recommendationRepository, HabitRepository habitRepository,
                          HabitCheckInRepository checkInRepository, HabitSessionRepository sessionRepository,
                          CheckInService checkInService, HabitService habitService, CoachModelClient modelClient,
                          AiProperties properties, AccessGuard accessGuard, TransactionTemplate transaction,
                          Clock clock) {
        this.recommendationRepository = recommendationRepository;
        this.habitRepository = habitRepository;
        this.checkInRepository = checkInRepository;
        this.sessionRepository = sessionRepository;
        this.checkInService = checkInService;
        this.habitService = habitService;
        this.modelClient = modelClient;
        this.properties = properties;
        this.accessGuard = accessGuard;
        this.transaction = transaction;
        this.clock = clock;
    }

    /**
     * Phân tích 7 ngày gần nhất và lưu đề xuất chờ xác nhận. Cố ý không có @Transactional: lời gọi AI có thể mất 10
     * giây, không được giữ kết nối MySQL trong lúc chờ.
     */
    public RecommendationResponse analyze(Long habitId) {
        Long userId = accessGuard.currentUserId();
        LocalDate today = today();
        Snapshot snapshot = transaction.execute(tx -> readSnapshot(habitId, today));
        modelClient.requireConfigured();
        reserveUsage(userId, today);
        CoachSuggestion suggestion;
        try {
            suggestion = CoachSuggestionValidator.validate(modelClient.suggest(snapshot.stats()), snapshot.stats());
        } catch (BusinessException ex) {
            if (ex.getErrorCode() == ErrorCode.AI_PROVIDER_UNAVAILABLE) {
                // Người dùng không nhận được gì từ nhà cung cấp nên không mất lượt
                transaction.executeWithoutResult(tx -> recommendationRepository.decrementUsage(userId, today));
            }
            throw ex;
        }
        AiRecommendation saved = recommendationRepository.save(new AiRecommendation(userId, habitId,
                snapshot.stats().currentTarget(), snapshot.days(), suggestion.suggestedTarget(),
                chooseDays(snapshot, suggestion.suggestedDaysPerWeek(), today),
                suggestion.summaryText(), suggestion.rationale(), clock.instant()));
        return RecommendationResponse.from(saved);
    }

    /** habitId, status null = không lọc. Luôn chỉ gồm đề xuất của người đang đăng nhập. */
    @Transactional(readOnly = true)
    public Page<RecommendationResponse> list(Long habitId, RecommendationStatus status, int page, int size) {
        return recommendationRepository.search(accessGuard.currentUserId(), habitId, status, PageRequest.of(page, size))
                .map(RecommendationResponse::from);
    }

    /** Áp dụng đề xuất: đổi mục tiêu và lịch của thói quen trong cùng transaction với việc chuyển sang ACCEPTED. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ConfirmRecommendationResponse confirm(Long recommendationId) {
        Habit habit = lockHabitOf(recommendationId);
        AiRecommendation recommendation = requirePending(recommendationId);
        if (habit.getStatus() == HabitStatus.ARCHIVED) {
            throw new BusinessException(ErrorCode.HABIT_ARCHIVED);
        }
        if (!recommendation.matches(habit)
                || recommendationRepository.existsByHabitIdAndIdGreaterThan(habit.getId(), recommendationId)) {
            throw new BusinessException(ErrorCode.RECOMMENDATION_OUTDATED);
        }
        LocalDate today = today();
        LocalDate lastCompleted = checkInRepository.findLastCompletedDate(habit.getId()).orElse(null);
        int streakBefore = habit.currentStreakOn(today, lastCompleted);
        habit.applySuggestion(recommendation.getSuggestedTarget(), recommendation.getSuggestedDays());
        if (habit.currentStreakOn(today, lastCompleted) < streakBefore) {
            // Ngày được thêm vào lịch rơi vào khoảng đã qua kể từ check-in gần nhất nên bị tính là bỏ lỡ
            throw new BusinessException(ErrorCode.STREAK_WOULD_BREAK);
        }
        recommendation.accept(clock.instant());
        recommendationRepository.flush();
        return new ConfirmRecommendationResponse(RecommendationResponse.from(recommendation),
                habitService.get(habit.getId()));
    }

    /** Từ chối: thói quen giữ nguyên. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RecommendationResponse reject(Long recommendationId) {
        lockHabitOf(recommendationId);
        AiRecommendation recommendation = requirePending(recommendationId);
        recommendation.reject();
        return RecommendationResponse.from(recommendation);
    }

    /** Khoá dòng thói quen để xác nhận, từ chối và sửa thói quen cùng lúc phải xếp hàng. */
    private Habit lockHabitOf(Long recommendationId) {
        Habit habit = recommendationRepository.findHabitIdById(recommendationId)
                .flatMap(habitRepository::findByIdForUpdate)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy đề xuất."));
        accessGuard.requireOwner(habit.getUserId());
        return habit;
    }

    private AiRecommendation requirePending(Long recommendationId) {
        AiRecommendation recommendation = recommendationRepository.findById(recommendationId).orElseThrow();
        if (!recommendation.isPending()) {
            throw new BusinessException(ErrorCode.RECOMMENDATION_ALREADY_RESOLVED);
        }
        return recommendation;
    }

    private void reserveUsage(Long userId, LocalDate today) {
        transaction.executeWithoutResult(tx -> {
            recommendationRepository.incrementUsage(userId, today);
            if (recommendationRepository.findUsage(userId, today) > properties.dailyLimit()) {
                throw new BusinessException(ErrorCode.AI_DAILY_LIMIT_REACHED, "Bạn đã dùng hết "
                        + properties.dailyLimit() + " lượt phân tích hôm nay. Hãy quay lại vào ngày mai.");
            }
        });
    }

    private Snapshot readSnapshot(Long habitId, LocalDate today) {
        Habit habit = habitRepository.findWithDetailsById(habitId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thói quen."));
        accessGuard.requireOwner(habit.getUserId());
        if (habit.getStatus() != HabitStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.HABIT_NOT_ACTIVE);
        }
        List<DailyProgress> week = checkInService.dailyProgress(habit, today, WINDOW_DAYS);
        if (week.stream().filter(DailyProgress::due).count() < MIN_DUE_DAYS) {
            throw new BusinessException(ErrorCode.INSUFFICIENT_HISTORY);
        }
        // Hôm nay chưa check-in thì chưa phải là bỏ lỡ
        List<DailyProgress> due = week.stream().filter(DailyProgress::due)
                .filter(day -> !day.localDate().equals(today) || day.achievedValue() != null).toList();
        LocalDate lastCompleted = checkInRepository.findLastCompletedDate(habitId).orElse(null);
        Instant windowStart = today.minusDays(WINDOW_DAYS - 1L)
                .atStartOfDay(accessGuard.currentUser().timezone()).toInstant();
        Double averageSessionSec = sessionRepository.averageCompletedSec(habitId, windowStart);
        OptionalDouble averageAchieved = due.stream().filter(day -> day.achievedValue() != null)
                .mapToInt(DailyProgress::achievedValue).average();
        int target = habit.getTargetValue();
        Set<Weekday> days = habit.getSchedule().getDaysOfWeek();
        CoachStats stats = new CoachStats(habit.getUnit(), target, days.size(), due.size(),
                (int) due.stream().filter(DailyProgress::completed).count(),
                averageAchieved.isPresent() ? round(averageAchieved.getAsDouble()) : null,
                averageSessionSec == null ? null : round(averageSessionSec / 60),
                habit.currentStreakOn(today, lastCompleted),
                CoachSuggestionValidator.minTarget(target), CoachSuggestionValidator.maxTarget(target));
        Set<Weekday> missed = due.stream().filter(day -> !day.completed())
                .map(day -> Weekday.of(day.localDate())).collect(Collectors.toSet());
        return new Snapshot(stats, days, missed, lastCompleted);
    }

    /**
     * AI chỉ đề xuất số ngày mỗi tuần, server chọn ngày cụ thể: bớt thì bỏ ngày vừa bị lỡ trước, thêm thì tránh những
     * ngày đã trôi qua từ lần đạt mục tiêu gần nhất vì chúng sẽ làm đứt chuỗi.
     */
    private static Set<Weekday> chooseDays(Snapshot snapshot, int count, LocalDate today) {
        Set<Weekday> days = EnumSet.copyOf(snapshot.days());
        int change = count - days.size();
        if (change < 0) {
            days.removeAll(pick(snapshot.days(), Comparator.comparing((Weekday day) -> !snapshot.missed().contains(day))
                    .thenComparing(Comparator.reverseOrder()), -change));
        } else if (change > 0) {
            Set<Weekday> passed = EnumSet.noneOf(Weekday.class);
            if (snapshot.lastCompleted() != null && snapshot.lastCompleted().isBefore(today)) {
                snapshot.lastCompleted().plusDays(1).datesUntil(today).limit(WINDOW_DAYS)
                        .forEach(date -> passed.add(Weekday.of(date)));
            }
            days.addAll(pick(EnumSet.complementOf(EnumSet.copyOf(days)),
                    Comparator.comparing((Weekday day) -> passed.contains(day)).thenComparing(Comparator.naturalOrder()), change));
        }
        return days;
    }

    private static List<Weekday> pick(Collection<Weekday> from, Comparator<Weekday> order, int count) {
        return from.stream().sorted(order).limit(count).toList();
    }

    private static double round(double value) {
        return Math.round(value * 10) / 10.0;
    }

    private LocalDate today() {
        return LocalDateResolver.resolve(clock.instant(), accessGuard.currentUser().timezone());
    }

    /**
     * Những gì đọc được trước khi gọi AI.
     *
     * @param missed        ngày trong tuần bị bỏ lỡ hoặc chưa đạt trong 7 ngày qua
     * @param lastCompleted ngày đạt mục tiêu gần nhất, null nếu chưa có
     */
    private record Snapshot(CoachStats stats, Set<Weekday> days, Set<Weekday> missed, LocalDate lastCompleted) {
    }
}
