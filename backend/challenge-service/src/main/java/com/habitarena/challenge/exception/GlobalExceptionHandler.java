package com.habitarena.challenge.exception;

import com.habitarena.challenge.config.CorrelationIdFilter;
import com.habitarena.challenge.dto.response.ErrorResponse;
import com.habitarena.challenge.dto.response.ErrorResponse.ErrorDetail;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.client.ResourceAccessException;

import java.util.List;

/**
 * Chuyển mọi exception thành ErrorResponse thống nhất (T003 mục 9.6),
 * kèm correlationId để nối log giữa Gateway và service.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BusinessException.class)
    ResponseEntity<ErrorResponse> handleBusiness(BusinessException ex, HttpServletRequest request) {
        return build(ex.getErrorCode(), ex.getMessage(), List.of(), request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest request) {
        List<ErrorDetail> details = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> new ErrorDetail(fe.getField(), fe.getDefaultMessage()))
                .toList();
        return build(ErrorCode.VALIDATION_ERROR, ErrorCode.VALIDATION_ERROR.getDefaultMessage(), details, request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ErrorResponse> handleUnreadable(HttpMessageNotReadableException ex, HttpServletRequest request) {
        return build(ErrorCode.VALIDATION_ERROR, "Dữ liệu gửi lên không đúng định dạng JSON.", List.of(), request);
    }

    /** Service khác không phản hồi / quá timeout khi gọi REST nội bộ → 503, không treo request. */
    @ExceptionHandler(ResourceAccessException.class)
    ResponseEntity<ErrorResponse> handleDownstreamUnavailable(ResourceAccessException ex, HttpServletRequest request) {
        log.warn("Downstream call failed on {} {}: {}", request.getMethod(), request.getRequestURI(), ex.getMessage());
        return build(ErrorCode.SERVICE_UNAVAILABLE, ErrorCode.SERVICE_UNAVAILABLE.getDefaultMessage(), List.of(), request);
    }

    /** Đường dẫn không tồn tại → 404 thay vì rơi vào lỗi 500 chung. */
    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ErrorResponse> handleNoResource(NoResourceFoundException ex, HttpServletRequest request) {
        return build(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy đường dẫn yêu cầu.", List.of(), request);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ErrorResponse> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Unexpected error on {} {}", request.getMethod(), request.getRequestURI(), ex);
        return build(ErrorCode.INTERNAL_ERROR, ErrorCode.INTERNAL_ERROR.getDefaultMessage(), List.of(), request);
    }

    private ResponseEntity<ErrorResponse> build(ErrorCode code, String message, List<ErrorDetail> details,
                                                HttpServletRequest request) {
        String correlationId = MDC.get(CorrelationIdFilter.MDC_KEY);
        return ResponseEntity.status(code.getStatus())
                .body(ErrorResponse.of(code.name(), message, details, correlationId));
    }
}
