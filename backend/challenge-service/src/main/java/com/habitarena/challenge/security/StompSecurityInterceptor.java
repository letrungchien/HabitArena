package com.habitarena.challenge.security;

import com.habitarena.challenge.exception.BusinessException;
import com.habitarena.challenge.exception.ErrorCode;
import com.habitarena.challenge.repository.LeaderboardRepository;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import java.security.Principal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Bảo vệ kênh WebSocket (US-09.1): kiểm tra JWT ở frame CONNECT và quyền ở frame SUBSCRIBE. Lỗi ném ra được
 * {@link StompErrorHandler} đổi thành frame ERROR rồi kết nối bị đóng.
 */
@Component
public class StompSecurityInterceptor implements ChannelInterceptor {

    static final String NOTIFICATIONS = "/user/queue/notifications";
    private static final Pattern CHALLENGE_CHANNEL =
            Pattern.compile("/topic/challenges/(\\d{1,18})/(?:leaderboard|activity)");
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtVerifier jwtVerifier;
    private final LeaderboardRepository leaderboardRepository;

    public StompSecurityInterceptor(JwtVerifier jwtVerifier, LeaderboardRepository leaderboardRepository) {
        this.jwtVerifier = jwtVerifier;
        this.leaderboardRepository = leaderboardRepository;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) {
            return message;
        }
        SimpMessageType type = accessor.getMessageType();
        if (type == SimpMessageType.CONNECT) {
            accessor.setUser(authenticate(accessor.getFirstNativeHeader(HttpHeaders.AUTHORIZATION)));
        } else if (type == SimpMessageType.SUBSCRIBE) {
            requireCanSubscribe(accessor.getUser(), accessor.getDestination());
        } else if (type == SimpMessageType.MESSAGE) {
            // Không chặn thì broker sẽ phát message giả của client tới mọi người đang nghe kênh
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return message;
    }

    private StompUser authenticate(String header) {
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        try {
            return new StompUser(jwtVerifier.verify(header.substring(BEARER_PREFIX.length()).trim()).userId());
        } catch (ExpiredJwtException ex) {
            throw new BusinessException(ErrorCode.TOKEN_EXPIRED);
        } catch (JwtException | IllegalArgumentException ex) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
    }

    /**
     * Chỉ cho đúng các kênh trong API contract. Kênh khác phải bị chặn vì broker hiểu cả mẫu như /topic/**, và kênh
     * cá nhân của người khác có tên thật dạng /queue/notifications-user{sessionId}.
     */
    private void requireCanSubscribe(Principal principal, String destination) {
        if (!(principal instanceof StompUser user)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        if (NOTIFICATIONS.equals(destination)) {
            return;
        }
        Matcher challenge = CHALLENGE_CHANNEL.matcher(destination == null ? "" : destination);
        if (!challenge.matches()) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        // Thử thách không tồn tại cũng báo như không phải thành viên
        leaderboardRepository.findViewer(Long.parseLong(challenge.group(1)), user.userId())
                .filter(viewer -> viewer.host() || viewer.active())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_CHALLENGE_MEMBER));
    }

    /** Tên là userId, dùng để đẩy tới /user/queue/** của đúng người. */
    record StompUser(long userId) implements Principal {

        @Override
        public String getName() {
            return String.valueOf(userId);
        }
    }
}
