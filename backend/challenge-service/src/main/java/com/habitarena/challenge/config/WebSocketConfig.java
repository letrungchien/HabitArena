package com.habitarena.challenge.config;

import com.habitarena.challenge.security.StompErrorHandler;
import com.habitarena.challenge.security.StompSecurityInterceptor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * WebSocket STOMP tại /ws (API contract phần II mục 1). Kênh chỉ đọc: server đẩy, client không gửi message.
 * Danh sách người đang nghe nằm trong bộ nhớ nên chỉ chạy đúng với một instance challenge-service.
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private static final long[] HEARTBEAT_MS = {10_000, 10_000};

    private final StompSecurityInterceptor securityInterceptor;
    private final StompErrorHandler errorHandler;
    private final TaskScheduler heartbeatScheduler;

    /** Scheduler do chính cấu hình WebSocket tạo ra, phải @Lazy để không phụ thuộc vòng. */
    public WebSocketConfig(StompSecurityInterceptor securityInterceptor, StompErrorHandler errorHandler,
                           @Lazy @Qualifier("messageBrokerTaskScheduler") TaskScheduler heartbeatScheduler) {
        this.securityInterceptor = securityInterceptor;
        this.errorHandler = errorHandler;
        this.heartbeatScheduler = heartbeatScheduler;
    }

    /**
     * Không giới hạn Origin ở đây vì Gateway đã chặn origin lạ, và xác thực bằng JWT trong frame CONNECT chứ không
     * bằng cookie nên trang web khác không mượn được phiên của người dùng.
     */
    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws").setAllowedOriginPatterns("*");
        registry.setErrorHandler(errorHandler);
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic", "/queue")
                .setHeartbeatValue(HEARTBEAT_MS)
                .setTaskScheduler(heartbeatScheduler);
        registry.setUserDestinationPrefix("/user");
        // Bảng xếp hạng cũ không được đến sau bảng mới
        registry.setPreservePublishOrder(true);
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(securityInterceptor);
    }
}
