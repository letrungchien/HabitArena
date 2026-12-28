package com.habitarena.auth.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import com.habitarena.auth.service.AdminUserService;
import com.habitarena.auth.service.ProfileService;
import com.habitarena.auth.service.ReminderCandidateService;
import com.habitarena.auth.service.AuthService;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Kiểm tra lớp JWT của service: thiếu/sai/hết hạn token → 401 đúng mã lỗi, token đúng → đi tiếp. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class JwtSecurityTest {

    /** Profile test không có database: thay các service cần repository JPA bằng mock. */
    @MockitoBean
    private AuthService authService;
    @MockitoBean
    private AdminUserService adminUserService;
    @MockitoBean
    private ProfileService profileService;
    @MockitoBean
    private ReminderCandidateService reminderCandidateService;

    private static final String SECRET = "test-secret-key-for-unit-tests-only-0123456789";
    private static final String PROTECTED = "/api/v1/anything";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void missingTokenReturns401Unauthorized() throws Exception {
        mockMvc.perform(get(PROTECTED))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }

    @Test
    void invalidTokenReturns401Unauthorized() throws Exception {
        mockMvc.perform(get(PROTECTED).header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }

    @Test
    void expiredTokenReturns401TokenExpired() throws Exception {
        String token = token(SECRET, Instant.now().minus(Duration.ofHours(1)));
        mockMvc.perform(get(PROTECTED).header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("TOKEN_EXPIRED"));
    }

    @Test
    void validTokenPassesSecurity() throws Exception {
        // Qua được lớp bảo mật; endpoint chưa tồn tại nên trả 404 thay vì 401
        String token = token(SECRET, Instant.now());
        mockMvc.perform(get(PROTECTED).header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    private static String token(String secret, Instant issuedAt) {
        return Jwts.builder()
                .issuer("habitarena")
                .subject("101")
                .claim("email", "chien@habitarena.vn")
                .claim("role", "MEMBER")
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(issuedAt.plus(Duration.ofMinutes(15))))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }
}
