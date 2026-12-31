package com.habitarena.challenge.service;

import com.habitarena.challenge.dto.response.NotificationResponse;
import com.habitarena.challenge.entity.Notification;
import com.habitarena.challenge.entity.NotificationType;
import com.habitarena.challenge.event.CheckInCompleted;
import com.habitarena.challenge.event.StreakAtRiskReminder;
import com.habitarena.challenge.exception.ResourceNotFoundException;
import com.habitarena.challenge.repository.NotificationRepository;
import com.habitarena.challenge.repository.ProcessedEventRepository;
import com.habitarena.challenge.security.AccessGuard;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

/** Lưu thông báo từ event Kafka (US-09.2) và phục vụ trung tâm thông báo (US-09.3). Đẩy WebSocket do nơi gọi làm. */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository repository;
    private final ProcessedEventRepository processedEventRepository;
    private final AccessGuard accessGuard;
    private final Clock clock;

    public NotificationService(NotificationRepository repository, ProcessedEventRepository processedEventRepository,
                               AccessGuard accessGuard, Clock clock) {
        this.repository = repository;
        this.processedEventRepository = processedEventRepository;
        this.accessGuard = accessGuard;
        this.clock = clock;
    }

    // ---------------------------------------------------------------- Tạo từ event

    /**
     * Trả về thông báo vừa tạo để đẩy cho người dùng. Rỗng khi event bị giao lặp, thói quen đã được nhắc trong ngày,
     * hoặc ngày cần nhắc đã qua (event nằm chờ lâu vì Kafka hoặc service tắt).
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Optional<Notification> createStreakReminder(String eventId, String consumerGroup,
                                                       StreakAtRiskReminder reminder) {
        Instant now = clock.instant();
        if (!processedEventRepository.markProcessed(eventId, consumerGroup, now)) {
            log.info("Skipped duplicate event {}", eventId);
            return Optional.empty();
        }
        Instant midnight = reminder.localDate().plusDays(1).atStartOfDay(ZoneId.of(reminder.timezoneIana()))
                .toInstant();
        if (!now.isBefore(midnight)) {
            log.info("Skipped expired reminder {}", eventId);
            return Optional.empty();
        }
        // Tính lại thay vì dùng hoursRemaining, vì event có thể đến trễ
        long hours = Math.ceilDiv(Duration.between(now, midnight).toMillis(), Duration.ofHours(1).toMillis());
        return repository.insert(reminder.userId(), NotificationType.STREAK_AT_RISK, reminder.habitId(),
                reminder.localDate(), "Sắp mất chuỗi %d ngày!".formatted(reminder.currentStreak()),
                "Còn %d giờ để check-in \"%s\".".formatted(hours, reminder.habitTitle()), now);
    }

    /** Báo cho các thành viên khác của những thử thách vừa được cộng XP. Chạy trong transaction cộng XP. */
    @Transactional
    public List<Notification> createCheckInNotifications(String eventId, CheckInCompleted checkIn) {
        Instant now = clock.instant();
        String name = checkIn.displayName() == null ? UserSummaryService.UNKNOWN_NAME : checkIn.displayName();
        return repository.findCheckInRecipients(eventId).stream()
                .flatMap(recipient -> repository.insert(recipient.userId(), NotificationType.CHALLENGE_CHECKIN,
                        checkIn.checkInId(), checkIn.localDate(), name + " vừa check-in",
                        "\"%s\" trong thử thách \"%s\".".formatted(checkIn.habitTitle(), recipient.challengeTitle()),
                        now).stream())
                .toList();
    }

    // ---------------------------------------------------------------- Trung tâm thông báo

    public Page<NotificationResponse> list(boolean unreadOnly, NotificationType type, int page, int size) {
        long userId = accessGuard.currentUserId();
        PageRequest pageable = PageRequest.of(page, size);
        List<NotificationResponse> items = repository.find(userId, unreadOnly, type, size, pageable.getOffset())
                .stream().map(NotificationResponse::of).toList();
        return new PageImpl<>(items, pageable, repository.count(userId, unreadOnly, type));
    }

    public long countUnread() {
        return repository.count(accessGuard.currentUserId(), true, null);
    }

    /** Đánh dấu lại lần nữa không báo lỗi. Thông báo của người khác trả 404 để không lộ sự tồn tại. */
    @Transactional
    public NotificationResponse markRead(long notificationId) {
        long userId = accessGuard.currentUserId();
        repository.markRead(notificationId, userId);
        return repository.findOwn(notificationId, userId).map(NotificationResponse::of)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thông báo."));
    }

    @Transactional
    public int markAllRead() {
        return repository.markAllRead(accessGuard.currentUserId());
    }
}
