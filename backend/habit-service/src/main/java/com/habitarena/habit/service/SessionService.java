package com.habitarena.habit.service;

import com.habitarena.habit.config.SessionProperties;
import com.habitarena.habit.dto.response.ErrorResponse.ErrorDetail;
import com.habitarena.habit.dto.response.SessionResponse;
import com.habitarena.habit.entity.Habit;
import com.habitarena.habit.entity.HabitSession;
import com.habitarena.habit.entity.HabitStatus;
import com.habitarena.habit.entity.SessionStatus;
import com.habitarena.habit.exception.BusinessException;
import com.habitarena.habit.exception.ErrorCode;
import com.habitarena.habit.exception.ResourceNotFoundException;
import com.habitarena.habit.repository.HabitRepository;
import com.habitarena.habit.repository.HabitSessionRepository;
import com.habitarena.habit.security.AccessGuard;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * State machine phiên bấm giờ (US-05.1 → US-05.5). Thời lượng chỉ tính theo giờ server.
 * Thứ tự khoá luôn là thói quen trước, phiên sau, để start và đổi trạng thái thói quen không deadlock.
 */
@Service
public class SessionService {

    private final HabitSessionRepository sessionRepository;
    private final HabitRepository habitRepository;
    private final AccessGuard accessGuard;
    private final SessionProperties properties;
    private final Clock clock;

    public SessionService(HabitSessionRepository sessionRepository, HabitRepository habitRepository,
                          AccessGuard accessGuard, SessionProperties properties, Clock clock) {
        this.sessionRepository = sessionRepository;
        this.habitRepository = habitRepository;
        this.accessGuard = accessGuard;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public SessionResponse start(Long habitId) {
        // Khoá thói quen: hai request start cùng lúc phải xếp hàng, request sau thấy phiên của request trước
        Habit habit = requireOwned(habitRepository.findByIdForUpdate(habitId));
        if (habit.getStatus() != HabitStatus.ACTIVE) {
            throw new BusinessException(ErrorCode.HABIT_NOT_ACTIVE);
        }
        Instant now = now();
        lockOpenSession(habitId).ifPresent(open -> {
            if (!open.isPastExpiry(now)) {
                throw new BusinessException(ErrorCode.SESSION_CONFLICT,
                        ErrorCode.SESSION_CONFLICT.getDefaultMessage(),
                        List.of(new ErrorDetail("activeSessionId", open.getId().toString())));
            }
            // Job chưa kịp đóng phiên bị bỏ quên. Ghi ngay để nhả active_lock_key trước khi INSERT
            open.expire();
            sessionRepository.saveAndFlush(open);
        });
        HabitSession session = sessionRepository.save(
                new HabitSession(habitId, habit.getUserId(), now, properties.maxDuration()));
        return SessionResponse.from(session, now);
    }

    /** Phiên đang mở để khôi phục đồng hồ; rỗng nếu không có hoặc đã quá hạn. */
    @Transactional(readOnly = true)
    public Optional<SessionResponse> getActive(Long habitId) {
        requireOwned(habitRepository.findById(habitId));
        Instant now = now();
        return findActive(habitId, now).map(session -> SessionResponse.from(session, now));
    }

    @Transactional
    public SessionResponse pause(Long sessionId) {
        Instant now = now();
        HabitSession session = lockForChange(sessionId, SessionStatus.PAUSED, now);
        session.pause(now);
        return SessionResponse.from(session, now);
    }

    @Transactional
    public SessionResponse resume(Long sessionId) {
        Instant now = now();
        HabitSession session = lockForChange(sessionId, SessionStatus.RUNNING, now);
        session.resume(now);
        return SessionResponse.from(session, now);
    }

    @Transactional
    public SessionResponse finish(Long sessionId) {
        Instant now = now();
        HabitSession session = lockForChange(sessionId, SessionStatus.COMPLETED, now);
        session.finish(now);
        return SessionResponse.from(session, now);
    }

    @Transactional
    public SessionResponse cancel(Long sessionId) {
        Instant now = now();
        HabitSession session = lockOwned(sessionId);
        requireTransition(session, SessionStatus.CANCELLED);
        session.cancel(now);
        return SessionResponse.from(session, now);
    }

    /** Thói quen bị tạm dừng/lưu trữ: huỷ phiên đang mở (US-04.4). Gọi khi đã khoá dòng thói quen. */
    @Transactional
    public void closeOpenSession(Long habitId) {
        Instant now = now();
        lockOpenSession(habitId).ifPresent(session -> {
            if (session.isPastExpiry(now)) {
                session.expire();
            } else {
                session.cancel(now);
            }
        });
    }

    @Transactional(readOnly = true)
    public Optional<Long> activeSessionId(Long habitId) {
        return findActive(habitId, now()).map(HabitSession::getId);
    }

    /** habitId → id phiên đang mở, cho danh sách thói quen của một người dùng. */
    @Transactional(readOnly = true)
    public Map<Long, Long> activeSessionIds(Long userId) {
        return sessionRepository.findByUserIdAndStatusInAndExpiresAtGreaterThanEqual(
                        userId, SessionStatus.OPEN, now()).stream()
                .collect(Collectors.toMap(HabitSession::getHabitId, HabitSession::getId));
    }

    /** Đóng mọi phiên quá hạn, trả về số phiên đã đóng. */
    @Transactional
    public int expireOverdue() {
        List<Long> ids = sessionRepository.findExpiredIds(SessionStatus.OPEN, now());
        return ids.isEmpty() ? 0 : sessionRepository.expireByIds(ids, SessionStatus.OPEN);
    }

    private Optional<HabitSession> findActive(Long habitId, Instant now) {
        return sessionRepository.findByHabitIdAndStatusInAndExpiresAtGreaterThanEqual(
                habitId, SessionStatus.OPEN, now);
    }

    /**
     * Tìm id trước rồi mới khoá theo khoá chính: khoá theo habit_id khi chưa có phiên nào sẽ khoá cả khoảng trống
     * trong index và làm các request start của thói quen khác deadlock.
     */
    private Optional<HabitSession> lockOpenSession(Long habitId) {
        return sessionRepository.findIdByHabitIdAndStatusIn(habitId, SessionStatus.OPEN)
                .flatMap(sessionRepository::findByIdForUpdate)
                .filter(session -> session.getStatus().isOpen());
    }

    /** Khoá phiên của người đang đăng nhập và kiểm tra còn hạn, đúng luật chuyển trạng thái. */
    private HabitSession lockForChange(Long sessionId, SessionStatus next, Instant now) {
        HabitSession session = lockOwned(sessionId);
        SessionStatus status = session.getStatus();
        if (status == SessionStatus.EXPIRED || (status.isOpen() && session.isPastExpiry(now))) {
            throw new BusinessException(ErrorCode.SESSION_EXPIRED);
        }
        requireTransition(session, next);
        return session;
    }

    private HabitSession lockOwned(Long sessionId) {
        HabitSession session = sessionRepository.findByIdForUpdate(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phiên."));
        accessGuard.requireOwner(session.getUserId());
        return session;
    }

    private static void requireTransition(HabitSession session, SessionStatus next) {
        if (!session.getStatus().canChangeTo(next)) {
            throw new BusinessException(ErrorCode.INVALID_STATE_TRANSITION,
                    "Không thể chuyển phiên từ " + session.getStatus() + " sang " + next + ".");
        }
    }

    private Habit requireOwned(Optional<Habit> found) {
        Habit habit = found.orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thói quen."));
        accessGuard.requireOwner(habit.getUserId());
        return habit;
    }

    /** Tròn giây cho khớp cột TIMESTAMP, xem {@link HabitSession}. */
    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.SECONDS);
    }
}
