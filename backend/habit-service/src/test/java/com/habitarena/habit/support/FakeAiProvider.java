package com.habitarena.habit.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

/**
 * Nhà cung cấp AI giả nói đúng giao thức HTTP kiểu OpenAI trên localhost, để test chạy qua Spring AI thật mà không cần
 * API key. Đặt trước câu trả lời bằng các hàm reply*; mọi request nhận được nằm trong {@link #requests()}.
 */
public final class FakeAiProvider implements AutoCloseable {

    /** Một request đã nhận: đường dẫn, header Authorization và body JSON. */
    public record Received(String path, String authorization, JsonNode body) {
        /** Toàn bộ nội dung gửi cho mô hình, gồm cả phần chỉ dẫn. */
        public String userMessage() {
            return body.at("/messages/1/content").asText();
        }
    }

    private interface Responder {
        void respond(HttpExchange exchange) throws IOException, InterruptedException;
    }

    private static final ObjectMapper JSON = new ObjectMapper();

    private final HttpServer server;
    private final List<Received> requests = new CopyOnWriteArrayList<>();
    private volatile Responder responder;

    public FakeAiProvider() {
        try {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        server.setExecutor(Executors.newCachedThreadPool(task -> {
            Thread thread = new Thread(task, "fake-ai");
            thread.setDaemon(true);
            return thread;
        }));
        server.createContext("/", exchange -> {
            requests.add(new Received(exchange.getRequestURI().getPath(),
                    exchange.getRequestHeaders().getFirst("Authorization"),
                    JSON.readTree(exchange.getRequestBody())));
            try (exchange) {
                responder.respond(exchange);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
        });
        server.start();
    }

    public String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/v1";
    }

    public List<Received> requests() {
        return requests;
    }

    public void clearRequests() {
        requests.clear();
    }

    /** Mô hình trả lời với nội dung này (HTTP 200). */
    public void replyContent(String content) {
        replyRaw(200, completion(content));
    }

    public void replyRaw(int status, String body) {
        responder = exchange -> send(exchange, status, body);
    }

    /** Trả lời đúng nhưng quá chậm: chưa gửi gì trong khoảng thời gian này. */
    public void replyAfter(long delayMs, String content) {
        responder = exchange -> {
            Thread.sleep(delayMs);
            send(exchange, 200, completion(content));
        };
    }

    /** Gửi header ngay rồi nhỏ giọt khoảng trắng: từng lần đọc đều nhanh nhưng cả câu trả lời thì không xong. */
    public void dripBody(long durationMs) {
        responder = exchange -> {
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, 0);
            long end = System.currentTimeMillis() + durationMs;
            while (System.currentTimeMillis() < end) {
                exchange.getResponseBody().write(' ');
                exchange.getResponseBody().flush();
                Thread.sleep(50);
            }
            exchange.getResponseBody().write(completion("{}").getBytes(StandardCharsets.UTF_8));
        };
    }

    /** Ngắt kết nối mà không trả lời. */
    public void dropConnection() {
        responder = HttpExchange::close;
    }

    @Override
    public void close() {
        server.stop(0);
    }

    private static String completion(String content) {
        try {
            Map<String, Object> message = new java.util.HashMap<>();
            message.put("role", "assistant");
            message.put("content", content);
            return JSON.writeValueAsString(Map.of("id", "cmpl-1", "object", "chat.completion", "created", 1,
                    "model", "fake-model",
                    "choices", List.of(Map.of("index", 0, "message", message, "finish_reason", "stop")),
                    "usage", Map.of("prompt_tokens", 1, "completion_tokens", 1, "total_tokens", 2)));
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private static void send(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }
}
