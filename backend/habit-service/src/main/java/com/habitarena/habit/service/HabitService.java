package com.habitarena.habit.service;

import com.habitarena.habit.dto.request.HabitRequest;
import com.habitarena.habit.dto.request.ScheduleRequest;
import com.habitarena.habit.dto.response.HabitResponse;
import com.habitarena.habit.dto.response.HabitSummary;
import com.habitarena.habit.entity.Category;
import com.habitarena.habit.entity.Habit;
import com.habitarena.habit.entity.HabitSchedule;
import com.habitarena.habit.entity.HabitStatus;
import com.habitarena.habit.entity.LocalDateResolver;
import com.habitarena.habit.exception.BusinessException;
import com.habitarena.habit.exception.ErrorCode;
import com.habitarena.habit.exception.ResourceNotFoundException;
import com.habitarena.habit.repository.CategoryRepository;
import com.habitarena.habit.repository.HabitCheckInRepository;
import com.habitarena.habit.repository.HabitCheckInRepository.LastCompleted;
import com.habitarena.habit.repository.HabitRepository;
import com.habitarena.habit.security.AccessGuard;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Nghiệp vụ thói quen (US-04.1 → US-04.5). Người dùng và múi giờ luôn lấy từ JWT qua {@link AccessGuard};
 * mọi thao tác trên một thói quen đều kiểm tra quyền sở hữu sau khi đọc từ DB.
 */
@Service
public class HabitService {

    /** Mặc định ẩn thói quen đã lưu trữ (US-04.2). */
    private static final Set<HabitStatus> DEFAULT_STATUSES = EnumSet.of(HabitStatus.ACTIVE, HabitStatus.PAUSED);

    private final HabitRepository habitRepository;
    private final CategoryRepository categoryRepository;
    private final HabitCheckInRepository checkInRepository;
    private final SessionService sessionService;
    private final AccessGuard accessGuard;
    private final Clock clock;

    public HabitService(HabitRepository habitRepository, CategoryRepository categoryRepository,
                        HabitCheckInRepository checkInRepository, SessionService sessionService, AccessGuard accessGuard, Clock clock) {
        this.habitRepository = habitRepository;
        this.categoryRepository = categoryRepository;
        this.checkInRepository = checkInRepository;
        this.sessionService = sessionService;
        this.accessGuard = accessGuard;
        this.clock = clock;
    }

    /** Tạo thói quen ACTIVE cùng lịch lặp trong một transaction. */
    @Transactional
    public HabitResponse create(HabitRequest request) {
        Category category = requireAvailableCategory(request.categoryId());
        Habit habit = habitRepository.saveAndFlush(new Habit(accessGuard.currentUserId(), category,
                request.title().trim(), request.unit().trim(), request.targetValue(), toSchedule(request.schedule())));
        return toResponse(habit);
    }

    /**
     * Danh sách thói quen của người đang đăng nhập (US-04.2, US-04.5).
     *
     * @param statuses   null hoặc rỗng = ACTIVE và PAUSED
     * @param categoryId null = mọi danh mục
     * @param todayOnly  chỉ lấy thói quen ACTIVE có lịch hôm nay theo múi giờ người dùng
     */
    @Transactional(readOnly = true)
    public List<HabitResponse> list(Collection<HabitStatus> statuses, Long categoryId, boolean todayOnly) {
        Collection<HabitStatus> effective = statuses == null || statuses.isEmpty() ? DEFAULT_STATUSES : statuses;
        LocalDate today = today();
        Long userId = accessGuard.currentUserId();
        Map<Long, Long> activeSessionIds = sessionService.activeSessionIds(userId);
        Set<Long> checkedInToday = checkInRepository.findHabitIdsCheckedInOn(userId, today);
        Map<Long, LocalDate> lastCompleted = checkInRepository.findLastCompletedDates(userId).stream()
                .collect(Collectors.toMap(LastCompleted::getHabitId, LastCompleted::getLocalDate));
        return habitRepository.search(userId, effective, categoryId).stream()
                .filter(habit -> !todayOnly || habit.isDueOn(today))
                .map(habit -> HabitResponse.from(habit, today, activeSessionIds.get(habit.getId()),
                        checkedInToday.contains(habit.getId()), lastCompleted.get(habit.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public HabitResponse get(Long habitId) {
        Habit habit = habitRepository.findWithDetailsById(habitId).orElseThrow(HabitService::habitNotFound);
        accessGuard.requireOwner(habit.getUserId());
        return toResponse(habit);
    }

    /** Cho service khác hỏi, không có JWT nên userId do bên gọi truyền vào. Không phải của người này → 404. */
    @Transactional(readOnly = true)
    public HabitSummary getSummary(Long habitId, Long userId) {
        return habitRepository.findById(habitId)
                .filter(habit -> habit.getUserId().equals(userId))
                .map(habit -> new HabitSummary(habit.getId(), habit.getTitle(), habit.getStatus()))
                .orElseThrow(HabitService::habitNotFound);
    }

    /** Sửa thông tin và lịch. Thói quen đã lưu trữ không được sửa (409 HABIT_ARCHIVED). */
    @Transactional
    public HabitResponse update(Long habitId, HabitRequest request) {
        Habit habit = findOwnedForUpdate(habitId);
        if (habit.getStatus() == HabitStatus.ARCHIVED) {
            throw new BusinessException(ErrorCode.HABIT_ARCHIVED, "Thói quen đã được lưu trữ, không thể sửa.");
        }
        // Danh mục đang gắn có thể đã bị admin ẩn: vẫn cho giữ lại, chỉ kiểm tra khi đổi danh mục (US-04.6)
        Category category = habit.getCategory().getId().equals(request.categoryId())
                ? habit.getCategory()
                : requireAvailableCategory(request.categoryId());
        habit.update(category, request.title().trim(), request.unit().trim(), request.targetValue(),
                toSchedule(request.schedule()));
        // flush để updated_at được ghi và trả về đúng giá trị mới
        return toResponse(habitRepository.saveAndFlush(habit));
    }

    /**
     * Tạm dừng / tiếp tục / lưu trữ (US-04.4). Sai luật chuyển → 400 INVALID_STATE_TRANSITION.
     * Tạm dừng hoặc lưu trữ thì phiên đang mở bị huỷ theo trong cùng transaction.
     */
    @Transactional
    public HabitResponse changeStatus(Long habitId, HabitStatus newStatus) {
        Habit habit = findOwnedForUpdate(habitId);
        if (!habit.getStatus().canChangeTo(newStatus)) {
            throw new BusinessException(ErrorCode.INVALID_STATE_TRANSITION,
                    "Không thể chuyển thói quen từ " + habit.getStatus() + " sang " + newStatus + ".");
        }
        habit.changeStatus(newStatus);
        if (newStatus != HabitStatus.ACTIVE) {
            sessionService.closeOpenSession(habitId);
        }
        return toResponse(habitRepository.saveAndFlush(habit));
    }

    /**
     * Khôi phục chuỗi đã đứt gần nhất, mỗi thói quen một lần. Ngày bỏ lỡ vẫn là bỏ lỡ trong lịch sử và tỷ lệ
     * hoàn thành. READ_COMMITTED để sau khi chờ khoá thấy check-in vừa được ghi.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public HabitResponse restoreStreak(Long habitId) {
        Habit habit = findOwnedForUpdate(habitId);
        if (habit.getStatus() != HabitStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.HABIT_NOT_ACTIVE);
        }
        if (habit.isStreakRestoreUsed()) {
            throw new BusinessException(ErrorCode.STREAK_RESTORE_USED);
        }
        LocalDate today = today();
        LocalDate lastCompleted = checkInRepository.findLastCompletedDate(habitId).orElse(null);
        boolean checkedInToday = checkInRepository.existsByHabitIdAndLocalDate(habitId, today);
        if (habit.restorableStreakOn(today, lastCompleted, checkedInToday) == 0) {
            throw new BusinessException(ErrorCode.STREAK_NOT_RESTORABLE);
        }
        habit.restoreStreak(today, lastCompleted);
        return toResponse(habitRepository.saveAndFlush(habit));
    }

    private Habit findOwnedForUpdate(Long habitId) {
        Habit habit = habitRepository.findByIdForUpdate(habitId).orElseThrow(HabitService::habitNotFound);
        accessGuard.requireOwner(habit.getUserId());
        return habit;
    }

    private Category requireAvailableCategory(Long categoryId) {
        return categoryRepository.findByIdAndActiveTrue(categoryId)
                .orElseThrow(() -> new BusinessException(ErrorCode.CATEGORY_NOT_AVAILABLE));
    }

    private HabitResponse toResponse(Habit habit) {
        LocalDate today = today();
        return HabitResponse.from(habit, today, sessionService.activeSessionId(habit.getId()).orElse(null),
                checkInRepository.existsByHabitIdAndLocalDate(habit.getId(), today),
                checkInRepository.findLastCompletedDate(habit.getId()).orElse(null));
    }

    /** Ngày hôm nay theo múi giờ người dùng, không phải theo giờ máy chủ (ADR-0004). */
    private LocalDate today() {
        return LocalDateResolver.resolve(clock.instant(), accessGuard.currentUser().timezone());
    }

    private static HabitSchedule toSchedule(ScheduleRequest schedule) {
        return new HabitSchedule(schedule.frequencyType(), schedule.daysOfWeek(),
                schedule.startDate(), schedule.endDate());
    }

    private static ResourceNotFoundException habitNotFound() {
        return new ResourceNotFoundException("Không tìm thấy thói quen.");
    }
}
