package com.habitarena.challenge.service;

import com.habitarena.challenge.dto.realtime.LeaderboardUpdated;
import com.habitarena.challenge.dto.realtime.MemberCheckedIn;
import com.habitarena.challenge.dto.realtime.RealtimeMessage;
import com.habitarena.challenge.dto.response.NotificationResponse;
import com.habitarena.challenge.entity.Notification;
import com.habitarena.challenge.event.CheckInCompleted;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.user.SimpSubscription;
import org.springframework.messaging.simp.user.SimpUser;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

import java.time.Clock;

/**
 * Đẩy cập nhật tới các trình duyệt đang mở qua WebSocket (US-09.1). Luôn gọi sau khi transaction đã commit.
 * Đẩy lỗi thì chỉ ghi log: dữ liệu đã lưu và client đọc lại được qua REST.
 */
@Component
public class RealtimePublisher {

    public static final String CHALLENGE_TOPIC_PREFIX = "/topic/challenges/";
    public static final String NOTIFICATION_QUEUE = "/queue/notifications";
    private static final int TOP_SIZE = 20;
    private static final Logger log = LoggerFactory.getLogger(RealtimePublisher.class);

    private final SimpMessagingTemplate messagingTemplate;
    private final SimpUserRegistry userRegistry;
    private final MessageChannel brokerChannel;
    private final LeaderboardService leaderboardService;
    private final Clock clock;

    public RealtimePublisher(SimpMessagingTemplate messagingTemplate, SimpUserRegistry userRegistry,
                             @Qualifier("brokerChannel") MessageChannel brokerChannel,
                             LeaderboardService leaderboardService, Clock clock) {
        this.messagingTemplate = messagingTemplate;
        this.userRegistry = userRegistry;
        this.brokerChannel = brokerChannel;
        this.leaderboardService = leaderboardService;
        this.clock = clock;
    }

    /** Gọi sau khi bảng xếp hạng đã được cập nhật. */
    public void publishCheckIn(XpService.Award award, CheckInCompleted checkIn) {
        int xp = checkIn.baseXp() + checkIn.streakBonusXp();
        for (long challengeId : award.challengeIds()) {
            quietly(() -> {
                sendToChallenge(challengeId, "activity", RealtimeMessage.MEMBER_CHECKED_IN,
                        new MemberCheckedIn(challengeId, checkIn.userId(), checkIn.displayName(),
                                checkIn.habitTitle(), checkIn.localDate(), xp, checkIn.currentStreak()));
                sendToChallenge(challengeId, "leaderboard", RealtimeMessage.LEADERBOARD_UPDATED,
                        new LeaderboardUpdated(challengeId, checkIn.userId(), xp,
                                leaderboardService.top(challengeId, TOP_SIZE)));
            });
        }
        award.notifications().forEach(this::publishNotification);
    }

    /** Người nhận không online thì message bị bỏ, họ đọc lại ở trung tâm thông báo. */
    public void publishNotification(Notification notification) {
        quietly(() -> messagingTemplate.convertAndSendToUser(String.valueOf(notification.userId()),
                NOTIFICATION_QUEUE, RealtimeMessage.of(RealtimeMessage.NOTIFICATION_CREATED, clock.instant(),
                        NotificationResponse.of(notification))));
    }

    /**
     * Ngắt các kênh của thử thách mà người vừa rời đang mở (US-07.4). Quyền chỉ được kiểm tra lúc SUBSCRIBE nên
     * không ngắt thì họ vẫn nhận cập nhật tới khi đóng trang.
     */
    public void removeMember(long challengeId, long userId) {
        quietly(() -> {
            SimpUser user = userRegistry.getUser(String.valueOf(userId));
            if (user == null) {
                return;
            }
            String prefix = CHALLENGE_TOPIC_PREFIX + challengeId + "/";
            user.getSessions().stream()
                    .flatMap(session -> session.getSubscriptions().stream())
                    .filter(subscription -> subscription.getDestination().startsWith(prefix))
                    .forEach(this::unsubscribe);
        });
    }

    private void unsubscribe(SimpSubscription subscription) {
        SimpMessageHeaderAccessor headers = SimpMessageHeaderAccessor.create(SimpMessageType.UNSUBSCRIBE);
        headers.setSessionId(subscription.getSession().getId());
        headers.setSubscriptionId(subscription.getId());
        brokerChannel.send(MessageBuilder.createMessage(new byte[0], headers.getMessageHeaders()));
    }

    private void sendToChallenge(long challengeId, String channel, String type, Object data) {
        messagingTemplate.convertAndSend(CHALLENGE_TOPIC_PREFIX + challengeId + "/" + channel,
                RealtimeMessage.of(type, clock.instant(), data));
    }

    private static void quietly(Runnable push) {
        try {
            push.run();
        } catch (RuntimeException ex) {
            log.warn("Realtime push failed", ex);
        }
    }
}
