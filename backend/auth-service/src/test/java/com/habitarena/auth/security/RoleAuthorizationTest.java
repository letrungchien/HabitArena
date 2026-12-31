package com.habitarena.auth.security;

import com.habitarena.auth.service.AdminUserService;
import com.habitarena.auth.service.ProfileService;
import com.habitarena.auth.service.ReminderCandidateService;
import com.habitarena.auth.service.AuthService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * T019: phân quyền theo vai trò tài khoản ở auth-service (lớp kiểm tra thứ hai sau Gateway).
 * /api/v1/admin/** chỉ SYSTEM_ADMIN; API thành viên mở cho cả MEMBER và SYSTEM_ADMIN.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RoleAuthorizationTest {

    /** Profile test không có database: thay các service cần JPA bằng mock. */
    @MockitoBean
    private AuthService authService;
    @MockitoBean
    private AdminUserService adminUserService;
    @MockitoBean
    private ProfileService profileService;
    @MockitoBean
    private ReminderCandidateService reminderCandidateService;

    private static final String SECRET = "test-secret-key-for-unit-tests-only-0123456789";
    private static final String ADMIN_API = "/api/v1/admin/users/999/unknown";
    private static final String MEMBER_API = "/api/v1/anything";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void memberGets403OnAdminApi() throws Exception {
        mockMvc.perform(get(ADMIN_API).header("Authorization", bearer("MEMBER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.error.message").value("Bạn không có quyền thực hiện thao tác này."));
    }

    @Test
    void systemAdminPassesAdminCheck() throws Exception {
        // Qua được phân quyền; đường dẫn chưa có controller nên trả 404 thay vì 403
        mockMvc.perform(get(ADMIN_API).header("Authorization", bearer("SYSTEM_ADMIN")))
                .andExpect(status().isNotFound());
    }

    @Test
    void anonymousGets401NotForbiddenOnAdminApi() throws Exception {
        mockMvc.perform(get(ADMIN_API))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }

    @Test
    void bothRolesCanUseMemberApis() throws Exception {
        mockMvc.perform(get(MEMBER_API).header("Authorization", bearer("MEMBER"))).andExpect(status().isNotFound());
        mockMvc.perform(get(MEMBER_API).header("Authorization", bearer("SYSTEM_ADMIN"))).andExpect(status().isNotFound());
    }

    @Test
    void unknownRoleInTokenCannotReachAdminApi() throws Exception {
        // Ví dụ token cũ còn mang vai trò CHALLENGE_HOST đã bỏ (ADR-0002)
        mockMvc.perform(get(ADMIN_API).header("Authorization", bearer("CHALLENGE_HOST")))
                .andExpect(status().isForbidden());
    }

    private static String bearer(String role) {
        Instant now = Instant.now();
        return "Bearer " + Jwts.builder()
                .issuer("habitarena")
                .subject("101")
                .claim("email", "chien@habitarena.vn")
                .claim("role", role)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(Duration.ofMinutes(15))))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }
}
