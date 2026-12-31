package com.habitarena.challenge.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.MessageHeaders;
import org.springframework.messaging.converter.StringMessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/** Trình duyệt giả lập: kết nối STOMP thật tới /ws rồi giữ lại các message và frame ERROR nhận được. */
public final class StompTestClient implements AutoCloseable {

    private static final int WAIT_SECONDS = 15;

    private final ObjectMapper objectMapper;
    private final ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
    private final CompletableFuture<String> error = new CompletableFuture<>();
    private final Map<String, BlockingQueue<String>> received = new ConcurrentHashMap<>();
    private final CompletableFuture<StompSession> connecting;

    /** @param token null = không gửi header Authorization */
    public StompTestClient(int port, String token, ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        scheduler.initialize();
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        client.setMessageConverter(new StringMessageConverter(StandardCharsets.UTF_8) {
            @Override
            protected boolean supportsMimeType(MessageHeaders headers) {
                return true;
            }
        });
        client.setTaskScheduler(scheduler);
        StompHeaders headers = new StompHeaders();
        if (token != null) {
            headers.add("Authorization", "Bearer " + token);
        }
        connecting = client.connectAsync("ws://localhost:" + port + "/ws", (WebSocketHttpHeaders) null, headers,
                new StompSessionHandlerAdapter() {
                    @Override
                    public void handleFrame(StompHeaders frame, Object payload) {
                        error.complete(frame.getFirst("message"));
                    }
                });
    }

    /** Server ghi nhận không đồng bộ: nơi gọi phải chờ thấy subscription trong SimpUserRegistry rồi mới đẩy message. */
    public StompTestClient subscribe(String destination) throws Exception {
        BlockingQueue<String> queue = received.computeIfAbsent(destination, key -> new LinkedBlockingQueue<>());
        session().subscribe(destination, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return String.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                queue.add((String) payload);
            }
        });
        return this;
    }

    public StompSession session() throws Exception {
        return connecting.get(WAIT_SECONDS, TimeUnit.SECONDS);
    }

    public JsonNode next(String destination) throws Exception {
        String message = received.get(destination).poll(WAIT_SECONDS, TimeUnit.SECONDS);
        assertThat(message).as("message trên " + destination).isNotNull();
        return objectMapper.readTree(message);
    }

    public int pending(String destination) {
        return received.get(destination).size();
    }

    /** Mã lỗi trong frame ERROR. */
    public String error() throws Exception {
        return error.get(WAIT_SECONDS, TimeUnit.SECONDS);
    }

    @Override
    public void close() {
        try {
            if (connecting.isDone() && !connecting.isCompletedExceptionally() && connecting.join().isConnected()) {
                connecting.join().disconnect();
            }
        } catch (MessageDeliveryException ex) {
            // Server vừa đóng kết nối trước (sau frame ERROR)
        } finally {
            scheduler.shutdown();
        }
    }
}
