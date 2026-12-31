package com.habitarena.habit.service;

import com.habitarena.habit.dto.request.CheckInRequest;
import com.habitarena.habit.dto.response.CheckInResponse;
import com.habitarena.habit.dto.response.CheckInResultResponse;
import com.habitarena.habit.dto.response.ErrorResponse.ErrorDetail;
import com.habitarena.habit.dto.response.HabitProgressResponse;
import com.habitarena.habit.dto.response.HabitProgressResponse.DailyProgress;
import com.habitarena.habit.entity.Habit;
import com.habitarena.habit.entity.HabitCheckIn;
import com.habitarena.habit.entity.HabitStatus;
import com.habitarena.habit.entity.LocalDateResolver;
import com.habitarena.habit.entity.SessionStatus;
import com.habitarena.habit.event.CheckInCompleted;
import com.habitarena.habit.event.EventType;
import com.habitarena.habit.event.OutboxWriter;
import com.habitarena.habit.exception.BusinessException;
import com.habitarena.habit.exception.ErrorCode;
import com.habitarena.habit.exception.ResourceNotFoundException;
import com.habitarena.habit.repository.HabitCheckInRepository;
import com.habitarena.habit.repository.HabitRepository;
import com.habitarena.habit.repository.HabitSessionRepository;
import com.habitarena.habit.security.AccessGuard;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Check-in hằng ngày, lịch sử và tiến độ (US-06.1 → US-06.4). Dòng thói quen được khoá trong lúc check-in nên các
 * request trùng phải xếp hàng; UNIQUE (habit_id, local_date) là lớp chặn cuối.
 */
@Service
public class CheckInService {

    private static final int DEFAULT_HISTORY_DAYS = 30;
    private static final int MAX_HISTORY_DAYS = 366;
    private static final String UNIQUE_HABIT_DATE = "uk_habit_checkins_habit_date";

    private final HabitCheckInRepository checkInRepository;
    private final HabitRepository habitRepository;
    private final HabitSessionRepository sessionRepository;
    private final OutboxWriter outboxWriter;
    private final AccessGuard accessGuard;
    private final Clock clock;

    public CheckInService(HabitCheckInRepository checkInRepository, HabitRepository habitRepository,
                          HabitSessionRepository sessionRepository, OutboxWriter outboxWriter,
                          AccessGuard accessGuard, Clock clock) {
        this.checkInRepository = checkInRepository;
        this.habitRepository = habitRepository;
        this.sessionRepository = sessionRepository;
        this.outboxWriter = outboxWriter;
        this.accessGuard = accessGuard;
        this.clock = clock;
    }

    /** Check-in hôm nay theo múi giờ người dùng. READ_COMMITTED để sau khi chờ khoá thấy check-in vừa được ghi. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CheckInResultResponse checkIn(Long habitId, CheckInRequest request) {
        Habit habit = requireOwned(habitRepository.findByIdForUpdate(habitId));
        if (habit.getStatus() != HabitStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.HABIT_NOT_ACTIVE);
        }
        requireFinishedSession(habitId, request.sessionId());
        HabitCheckIn checkIn = newCheckIn(habit, request.sessionId(), request.achievedValue(), request.note());
        findBlocker(habit, checkIn).ifPresent(code -> {
            throw new BusinessException(code);
        });
        return save(habit, checkIn);
    }

    /** Dựng check-in, chưa ghi. Đồng hồ chỉ đọc một lần ở đây nên ngày không đổi giữa chừng khi qua nửa đêm. */
    public HabitCheckIn newCheckIn(Habit habit, Long sessionId, Integer achievedValue, String note) {
        String trimmed = note == null || note.isBlank() ? null : note.trim();
        return new HabitCheckIn(habit, sessionId, achievedValue, trimmed,
                clock.instant(), accessGuard.currentUser().timezone());
    }

    /** Lý do không check-in được vào ngày này, rỗng nếu được. Gọi khi đã khoá dòng thói quen. */
    public Optional<ErrorCode> findBlocker(Habit habit, HabitCheckIn checkIn) {
        if (!habit.isDueOn(checkIn.getLocalDate())) {
            return Optional.of(ErrorCode.HABIT_NOT_DUE_TODAY);
        }
        return checkInRepository.existsByHabitIdAndLocalDate(habit.getId(), checkIn.getLocalDate())
                ? Optional.of(ErrorCode.CHECKIN_ALREADY_EXISTS)
                : Optional.empty();
    }

    /**
     * Ghi check-in, cập nhật chuỗi và ghi event CheckInCompleted trong transaction đang mở, sau khi
     * {@link #findBlocker} trả về rỗng.
     */
    public CheckInResultResponse save(Habit habit, HabitCheckIn checkIn) {
        LocalDate today = checkIn.getLocalDate();
        LocalDate lastCompleted = checkInRepository.findLastCompletedDate(habit.getId()).orElse(null);
        try {
            checkInRepository.saveAndFlush(checkIn);
        } catch (DataIntegrityViolationException ex) {
            if (String.valueOf(ex.getMessage()).contains(UNIQUE_HABIT_DATE)) {
                throw new BusinessException(ErrorCode.CHECKIN_ALREADY_EXISTS);
            }
            throw ex;
        }
        if (checkIn.isCompleted()) {
            if (lastCompleted != null && lastCompleted.isAfter(today)) {
                // Người dùng vừa đổi sang múi giờ phía tây: check-in này nằm trước check-in gần nhất
                habit.recountStreak(checkInRepository.findCompletedDatesNewestFirst(habit.getId()));
            } else {
                habit.extendStreak(today, lastCompleted);
            }
            lastCompleted = lastCompleted != null && lastCompleted.isAfter(today) ? lastCompleted : today;
        }
        int currentStreak = habit.currentStreakOn(today, lastCompleted);
        String eventId = UUID.randomUUID().toString();
        // displayName để trống: habit-service không có tên người dùng, nơi hiển thị tự hỏi auth-service
        outboxWriter.write(EventType.CHECK_IN_COMPLETED, eventId, checkIn.getId(), checkIn.getCheckedInAtUtc(),
                CheckInCompleted.of(habit, checkIn, null, currentStreak));
        List<DailyProgress> week = dailyProgress(habit, today, 7);
        return new CheckInResultResponse(CheckInResponse.from(checkIn),
                currentStreak, habit.getBestStreak(), completionRate(week), eventId);
    }

    /**
     * Lịch sử mới nhất trước.
     *
     * @param from null = 30 ngày trước ngày kết thúc
     * @param to   null = hôm nay
     */
    @Transactional(readOnly = true)
    public Page<CheckInResponse> history(Long habitId, LocalDate from, LocalDate to, int page, int size) {
        requireOwned(habitRepository.findById(habitId));
        LocalDate end = to == null ? today() : to;
        LocalDate start = from == null ? end.minusDays(DEFAULT_HISTORY_DAYS) : from;
        if (start.isAfter(end)) {
            throw invalid("from", "phải trước hoặc bằng ngày kết thúc");
        }
        if (ChronoUnit.DAYS.between(start, end) >= MAX_HISTORY_DAYS) {
            throw invalid("from", "khoảng ngày tối đa " + MAX_HISTORY_DAYS + " ngày");
        }
        return checkInRepository.findByHabitIdAndLocalDateBetweenOrderByLocalDateDesc(
                habitId, start, end, PageRequest.of(page, size)).map(CheckInResponse::from);
    }

    @Transactional(readOnly = true)
    public HabitProgressResponse progress(Long habitId, int days) {
        Habit habit = requireOwned(habitRepository.findById(habitId));
        LocalDate today = today();
        List<DailyProgress> all = dailyProgress(habit, today, Math.max(days, 30));
        return new HabitProgressResponse(habitId,
                habit.currentStreakOn(today, checkInRepository.findLastCompletedDate(habitId).orElse(null)),
                habit.getBestStreak(), completionRate(lastDays(all, 7)), completionRate(lastDays(all, 30)),
                checkInRepository.sumAchievedValue(habitId), lastDays(all, days));
    }

    /** Mỗi ngày một phần tử, cũ nhất trước, phần tử cuối là today. Gọi trong transaction đang mở. */
    List<DailyProgress> dailyProgress(Habit habit, LocalDate today, int days) {
        LocalDate first = today.minusDays(days - 1L);
        Map<LocalDate, HabitCheckIn> byDate = checkInRepository
                .findByHabitIdAndLocalDateBetween(habit.getId(), first, today).stream()
                .collect(Collectors.toMap(HabitCheckIn::getLocalDate, Function.identity()));
        return first.datesUntil(today.plusDays(1)).map(date -> {
            HabitCheckIn checkIn = byDate.get(date);
            // Có check-in nghĩa là hôm đó đến lịch, dù lịch đã được sửa về sau
            return new DailyProgress(date, checkIn != null || habit.getSchedule().isDueOn(date),
                    checkIn != null && checkIn.isCompleted(), checkIn == null ? null : checkIn.getAchievedValue());
        }).toList();
    }

    /** Làm tròn 2 chữ số; 0 nếu không có ngày nào đến lịch. */
    private static double completionRate(List<DailyProgress> days) {
        long due = days.stream().filter(DailyProgress::due).count();
        long completed = days.stream().filter(DailyProgress::completed).count();
        return due == 0 ? 0 : Math.round(100.0 * completed / due) / 100.0;
    }

    private static List<DailyProgress> lastDays(List<DailyProgress> days, int count) {
        return days.subList(days.size() - count, days.size());
    }

    /** Khoá ngoại chỉ đảm bảo phiên tồn tại, nên phải kiểm tra phiên thuộc đúng thói quen và đã hoàn thành. */
    private void requireFinishedSession(Long habitId, Long sessionId) {
        if (sessionId == null) {
            return;
        }
        sessionRepository.findById(sessionId)
                .filter(session -> session.getHabitId().equals(habitId)
                        && session.getStatus() == SessionStatus.COMPLETED)
                .orElseThrow(() -> invalid("sessionId", "không phải phiên đã hoàn thành của thói quen này"));
    }

    private Habit requireOwned(Optional<Habit> found) {
        Habit habit = found.orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thói quen."));
        accessGuard.requireOwner(habit.getUserId());
        return habit;
    }

    private LocalDate today() {
        return LocalDateResolver.resolve(clock.instant(), accessGuard.currentUser().timezone());
    }

    private static BusinessException invalid(String field, String message) {
        return new BusinessException(ErrorCode.VALIDATION_ERROR, ErrorCode.VALIDATION_ERROR.getDefaultMessage(),
                List.of(new ErrorDetail(field, message)));
    }
}
