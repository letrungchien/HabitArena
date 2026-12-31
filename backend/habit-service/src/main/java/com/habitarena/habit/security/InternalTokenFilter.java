package com.habitarena.habit.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitarena.habit.config.CorrelationIdFilter;
import com.habitarena.habit.dto.response.ErrorResponse;
import com.habitarena.habit.exception.ErrorCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

/**
 * Bảo vệ API nội bộ /internal/** (T006 mục 4.4): chỉ service khác trong mạng Docker gọi được,
 * kèm header X-Internal-Token khớp biến môi trường INTERNAL_API_TOKEN.
 * Gateway đã chặn /internal/** từ bên ngoài; filter này là lớp bảo vệ thứ hai.
 * Chưa cấu hình token thì từ chối mọi request nội bộ (an toàn mặc định).
 */
@Component
public class InternalTokenFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Internal-Token";

    private final byte[] expectedToken;
    private final ObjectMapper objectMapper;

    public InternalTokenFilter(@Value("${habitarena.internal.token:}") String token, ObjectMapper objectMapper) {
        this.expectedToken = token.getBytes(StandardCharsets.UTF_8);
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/internal/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String provided = request.getHeader(HEADER);
        boolean valid = expectedToken.length > 0
                && provided != null
                && MessageDigest.isEqual(expectedToken, provided.getBytes(StandardCharsets.UTF_8));
        if (valid) {
            chain.doFilter(request, response);
            return;
        }
        ErrorCode code = ErrorCode.FORBIDDEN;
        response.setStatus(code.getStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getOutputStream(), ErrorResponse.of(
                code.name(), "API nội bộ chỉ dành cho các service của HabitArena.", List.of(),
                MDC.get(CorrelationIdFilter.MDC_KEY)));
    }
}
