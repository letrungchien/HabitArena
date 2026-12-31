package com.habitarena.gateway.exception;

import com.habitarena.gateway.security.SecurityErrorWriter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.web.reactive.error.ErrorWebExceptionHandler;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.io.IOException;
import java.util.concurrent.TimeoutException;

/**
 * Lỗi phát sinh tại Gateway được trả theo đúng ErrorResponse của API contract (T029):
 * - Service đích tắt, mất kết nối hoặc phản hồi quá lâu → 503 SERVICE_UNAVAILABLE.
 * - Đường dẫn không thuộc route nào → 404 RESOURCE_NOT_FOUND.
 * - Lỗi khác → 500 INTERNAL_ERROR, chi tiết chỉ ghi log.
 * Response lỗi do chính service trả về (4xx, 5xx) đi qua nguyên vẹn, không vào đây.
 */
@Component
@Order(-2) // trước DefaultErrorWebExceptionHandler (-1) của Spring Boot
public class GatewayErrorHandler implements ErrorWebExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GatewayErrorHandler.class);

    private final SecurityErrorWriter errorWriter;

    public GatewayErrorHandler(SecurityErrorWriter errorWriter) {
        this.errorWriter = errorWriter;
    }

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
        // Đã gửi một phần response cho client: không ghi đè được, để Spring đóng kết nối
        if (exchange.getResponse().isCommitted()) {
            return Mono.error(ex);
        }
        String request = exchange.getRequest().getMethod() + " " + exchange.getRequest().getPath().value();

        if (isServiceUnavailable(ex)) {
            log.warn("Service unavailable on {}: {}", request, ex.toString());
            return errorWriter.write(exchange, HttpStatus.SERVICE_UNAVAILABLE,
                    "SERVICE_UNAVAILABLE", "Dịch vụ tạm thời không khả dụng. Vui lòng thử lại sau.");
        }
        if (ex instanceof ResponseStatusException statusException) {
            HttpStatusCode code = statusException.getStatusCode();
            if (code.value() == HttpStatus.NOT_FOUND.value()) {
                return errorWriter.write(exchange, HttpStatus.NOT_FOUND,
                        "RESOURCE_NOT_FOUND", "Không tìm thấy đường dẫn yêu cầu.");
            }
            HttpStatus status = HttpStatus.resolve(code.value());
            if (status != null && status.is4xxClientError()) {
                return errorWriter.write(exchange, status, "VALIDATION_ERROR", "Yêu cầu không hợp lệ.");
            }
        }
        log.error("Unexpected gateway error on {}", request, ex);
        return errorWriter.write(exchange, HttpStatus.INTERNAL_SERVER_ERROR,
                "INTERNAL_ERROR", "Đã có lỗi xảy ra, vui lòng thử lại sau.");
    }

    /** Không kết nối được / đứt kết nối (IOException) hoặc quá response-timeout (Gateway báo 504). */
    private static boolean isServiceUnavailable(Throwable ex) {
        if (ex instanceof ResponseStatusException statusException) {
            int status = statusException.getStatusCode().value();
            return status == HttpStatus.GATEWAY_TIMEOUT.value() || status == HttpStatus.SERVICE_UNAVAILABLE.value();
        }
        return ex instanceof IOException || ex instanceof TimeoutException;
    }
}
