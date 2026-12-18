package com.habitarena.habit.service;

import com.habitarena.habit.dto.request.HabitRequest;
import com.habitarena.habit.dto.request.ScheduleRequest;
import com.habitarena.habit.dto.response.HabitResponse;
import com.habitarena.habit.entity.Category;
import com.habitarena.habit.entity.Habit;
import com.habitarena.habit.entity.HabitSchedule;
import com.habitarena.habit.entity.HabitStatus;
import com.habitarena.habit.exception.BusinessException;
import com.habitarena.habit.exception.ErrorCode;
import com.habitarena.habit.exception.ResourceNotFoundException;
import com.habitarena.habit.repository.CategoryRepository;
import com.habitarena.habit.repository.HabitRepository;
import com.habitarena.habit.security.AccessGuard;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Nghiệp vụ thói quen (US-04.1 → US-04.5). Người dùng và múi giờ luôn lấy từ JWT qua {@link AccessGuard};
 * mọi thao tác trên một thói quen đều kiểm tra quyền sở hữu sau khi đọc từ DB.
 */
@Service
public class HabitService {

    private final HabitRepository habitRepository;
    private final CategoryRepository categoryRepository;
    private final AccessGuard accessGuard;
    private final Clock clock;

    public HabitService(HabitRepository habitRepository, CategoryRepository categoryRepository,
                        AccessGuard accessGuard, Clock clock) {
        this.habitRepository = habitRepository;
        this.categoryRepository = categoryRepository;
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

    @Transactional(readOnly = true)
    public HabitResponse get(Long habitId) {
        Habit habit = habitRepository.findWithDetailsById(habitId).orElseThrow(HabitService::habitNotFound);
        accessGuard.requireOwner(habit.getUserId());
        return toResponse(habit);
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
     * Khi có bảng phiên (T035), chuyển sang PAUSED/ARCHIVED phải huỷ phiên đang mở ở đây.
     */
    @Transactional
    public HabitResponse changeStatus(Long habitId, HabitStatus newStatus) {
        Habit habit = findOwnedForUpdate(habitId);
        if (!habit.getStatus().canChangeTo(newStatus)) {
            throw new BusinessException(ErrorCode.INVALID_STATE_TRANSITION,
                    "Không thể chuyển thói quen từ " + habit.getStatus() + " sang " + newStatus + ".");
        }
        habit.changeStatus(newStatus);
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
        return HabitResponse.from(habit, today());
    }

    /** Ngày hôm nay theo múi giờ người dùng, không phải theo giờ máy chủ (ADR-0004). */
    private LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), accessGuard.currentUser().timezone());
    }

    private static HabitSchedule toSchedule(ScheduleRequest schedule) {
        return new HabitSchedule(schedule.frequencyType(), schedule.daysOfWeek(),
                schedule.startDate(), schedule.endDate());
    }

    private static ResourceNotFoundException habitNotFound() {
        return new ResourceNotFoundException("Không tìm thấy thói quen.");
    }
}
