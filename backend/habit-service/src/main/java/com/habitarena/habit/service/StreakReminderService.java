package com.habitarena.habit.service;

import com.habitarena.habit.entity.Habit;
import com.habitarena.habit.entity.LocalDateResolver;
import com.habitarena.habit.event.EventType;
import com.habitarena.habit.event.OutboxWriter;
import com.habitarena.habit.event.StreakAtRiskReminder;
import com.habitarena.habit.repository.HabitCheckInRepository;
import com.habitarena.habit.repository.HabitCheckInRepository.LastCompleted;
import com.habitarena.habit.repository.HabitRepository;
import com.habitarena.habit.repository.OutboxEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Tìm thói quen sắp mất chuỗi của một người dùng và ghi event nhắc vào outbox (US-09.2, ADR-0006). */
@Service
public class StreakReminderService {

    private final HabitRepository habitRepository;
    private final HabitCheckInRepository checkInRepository;
    private final OutboxEventRepository outboxRepository;
    private final OutboxWriter outboxWriter;

    public StreakReminderService(HabitRepository habitRepository, HabitCheckInRepository checkInRepository,
                                 OutboxEventRepository outboxRepository, OutboxWriter outboxWriter) {
        this.habitRepository = habitRepository;
        this.checkInRepository = checkInRepository;
        this.outboxRepository = outboxRepository;
        this.outboxWriter = outboxWriter;
    }

    /** Trả về số nhắc nhở mới. Gọi lại trong cùng ngày địa phương thì không ghi thêm. */
    @Transactional
    public int remind(Long userId, ZoneId timezone, Instant now) {
        LocalDate today = LocalDateResolver.resolve(now, timezone);
        List<Habit> habits = habitRepository.findActiveWithStreak(userId).stream()
                .filter(habit -> habit.isDueOn(today))
                .toList();
        if (habits.isEmpty()) {
            return 0;
        }
        Set<Long> checkedIn = checkInRepository.findHabitIdsCheckedInOn(userId, today);
        Map<Long, LocalDate> lastCompleted = checkInRepository.findLastCompletedDates(userId).stream()
                .collect(Collectors.toMap(LastCompleted::getHabitId, LastCompleted::getLocalDate));
        Set<String> reminded = outboxRepository.findExistingEventIds(habits.stream()
                .map(habit -> StreakAtRiskReminder.eventId(userId, habit.getId(), today))
                .toList());

        int created = 0;
        for (Habit habit : habits) {
            String eventId = StreakAtRiskReminder.eventId(userId, habit.getId(), today);
            // current_streak trong DB vẫn > 0 khi chuỗi đã đứt từ hôm trước, nên phải tính lại
            int streak = habit.currentStreakOn(today, lastCompleted.get(habit.getId()));
            if (streak == 0 || checkedIn.contains(habit.getId()) || reminded.contains(eventId)) {
                continue;
            }
            outboxWriter.write(EventType.STREAK_AT_RISK, eventId, habit.getId(), now.truncatedTo(ChronoUnit.SECONDS),
                    new StreakAtRiskReminder(userId, habit.getId(), habit.getTitle(), today, timezone.getId(),
                            streak, hoursUntilMidnight(now, today, timezone)));
            created++;
        }
        return created;
    }

    /** Làm tròn lên: 21:00 còn 3 giờ, 23:30 còn 1 giờ. */
    private static int hoursUntilMidnight(Instant now, LocalDate today, ZoneId timezone) {
        Instant midnight = today.plusDays(1).atStartOfDay(timezone).toInstant();
        return (int) Math.ceilDiv(Duration.between(now, midnight).toMillis(), Duration.ofHours(1).toMillis());
    }
}
