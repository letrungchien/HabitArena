package com.habitarena.auth.security;

import com.habitarena.auth.service.AdminUserService;
import com.habitarena.auth.service.ProfileService;
import com.habitarena.auth.service.ReminderCandidateService;
import com.habitarena.auth.service.AuthService;
import com.habitarena.auth.support.TestJwt;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * T020: các trường hợp lỗi của auth-service. Mọi lỗi phải trả đúng HTTP status, đúng mã lỗi
 * của API contract và không gọi vào nghiệp vụ (service mock không được chạm tới).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthErrorScenariosTest {

    /** Profile test không có database: thay các service cần repository JPA bằng mock. */
    @MockitoBean
    private AuthService authService;
    @MockitoBean
    private AdminUserService adminUserService;
    @MockitoBean
    private ProfileService profileService;
    @MockitoBean
    private ReminderCandidateService reminderCandidateService;

    @Autowired
    private MockMvc mockMvc;

    @AfterEach
    void businessLogicIsNeverReached() {
        verifyNoInteractions(authService, adminUserService);
    }

    @Nested
    class NotLoggedIn401 {

        @Test
        void missingAuthorizationHeader() throws Exception {
            expectError(logout(null), 401, "UNAUTHORIZED");
        }

        @ParameterizedTest
        @ValueSource(strings = {"Basic Y2hpZW46SGFiaXQyMDI2", "Bearer", "Bearer ", "bearer abc", "Token abc"})
        void wrongAuthorizationScheme(String header) throws Exception {
            expectError(mockMvc.perform(logoutRequest().header("Authorization", header)), 401, "UNAUTHORIZED");
        }

        @Test
        void tokenSignedWithAnotherKey() throws Exception {
            expectError(logout(TestJwt.signedWithOtherKey()), 401, "UNAUTHORIZED");
        }

        @Test
        void unsignedTokenWithAlgNone() throws Exception {
            expectError(logout(TestJwt.unsigned()), 401, "UNAUTHORIZED");
        }

        @Test
        void tokenFromAnotherIssuer() throws Exception {
            expectError(logout(TestJwt.wrongIssuer()), 401, "UNAUTHORIZED");
        }

        @Test
        void tokenWithoutRoleClaim() throws Exception {
            expectError(logout(TestJwt.withoutRole()), 401, "UNAUTHORIZED");
        }

        @Test
        void tokenWithNonNumericUserId() throws Exception {
            expectError(logout(TestJwt.nonNumericSubject()), 401, "UNAUTHORIZED");
        }

        @Test
        void tamperedPayload() throws Exception {
            // Đổi role trong payload thành SYSTEM_ADMIN nhưng giữ chữ ký cũ → chữ ký không khớp
            String[] parts = TestJwt.member().split("\\.");
            String payload = new String(java.util.Base64.getUrlDecoder().decode(parts[1]))
                    .replace("MEMBER", "SYSTEM_ADMIN");
            String forged = parts[0] + "." + java.util.Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(payload.getBytes()) + "." + parts[2];
            expectError(mockMvc.perform(get("/api/v1/admin/users").header("Authorization", "Bearer " + forged)),
                    401, "UNAUTHORIZED");
        }
    }

    @Nested
    class ExpiredToken401 {

        @Test
        void expiredTokenGetsTokenExpiredSoFrontendCanRefresh() throws Exception {
            expectError(logout(TestJwt.expired()), 401, "TOKEN_EXPIRED")
                    .andExpect(jsonPath("$.error.message").value("Phiên đăng nhập đã hết hạn."));
        }

        @Test
        void expiredAdminTokenGets401NotForbidden() throws Exception {
            expectError(mockMvc.perform(get("/api/v1/admin/users")
                    .header("Authorization", "Bearer " + TestJwt.expiredAdmin())), 401, "TOKEN_EXPIRED");
        }

        @Test
        void expiredForgedTokenDoesNotRevealExpiry() throws Exception {
            // Chữ ký được kiểm tra trước hạn dùng: token giả không được nhận mã TOKEN_EXPIRED
            expectError(logout(TestJwt.expiredAndSignedWithOtherKey()), 401, "UNAUTHORIZED");
        }
    }

    @Nested
    class NoPermission403 {

        @Test
        void memberListingUsers() throws Exception {
            expectError(mockMvc.perform(get("/api/v1/admin/users")
                    .header("Authorization", "Bearer " + TestJwt.member())), 403, "FORBIDDEN");
        }

        @Test
        void memberPromotingThemselves() throws Exception {
            expectError(mockMvc.perform(patch("/api/v1/admin/users/101/role")
                    .header("Authorization", "Bearer " + TestJwt.member())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"role\":\"SYSTEM_ADMIN\"}")), 403, "FORBIDDEN");
        }
    }

    @Nested
    class InvalidInput400 {

        @Test
        void loginWithEmptyBodyListsMissingFields() throws Exception {
            expectError(postJson("/api/v1/auth/login", "{}"), 400, "VALIDATION_ERROR")
                    .andExpect(jsonPath("$.error.details[?(@.field == 'email')].message").value("Vui lòng nhập email."))
                    .andExpect(jsonPath("$.error.details[?(@.field == 'password')].message")
                            .value("Vui lòng nhập mật khẩu."));
        }

        @Test
        void loginWithBlankStrings() throws Exception {
            expectError(postJson("/api/v1/auth/login", "{\"email\":\"   \",\"password\":\"\"}"), 400, "VALIDATION_ERROR")
                    .andExpect(jsonPath("$.error.details.length()").value(2));
        }

        @ParameterizedTest
        @ValueSource(strings = {"{\"email\":", "not json", "[]", "{\"email\": 123, \"password\": {}}"})
        void malformedJson(String body) throws Exception {
            expectError(postJson("/api/v1/auth/login", body), 400, "VALIDATION_ERROR");
        }

        @Test
        void registerWithTooLongValues() throws Exception {
            String longEmail = "a".repeat(140) + "@habitarena.vn";
            String longPassword = "a1".repeat(37);
            String body = """
                    {"email":"%s","password":"%s","displayName":"%s","timezoneIana":"%s"}
                    """.formatted(longEmail, longPassword, "C".repeat(101), "A".repeat(65));
            expectError(postJson("/api/v1/auth/register", body), 400, "VALIDATION_ERROR")
                    .andExpect(jsonPath("$.error.details[?(@.field == 'email')]").exists())
                    .andExpect(jsonPath("$.error.details[?(@.field == 'password')]").exists())
                    .andExpect(jsonPath("$.error.details[?(@.field == 'displayName')]").exists())
                    .andExpect(jsonPath("$.error.details[?(@.field == 'timezoneIana')]").exists());
        }

        @ParameterizedTest
        @ValueSource(strings = {"onlyletters", "12345678", "a1"})
        void registerWithWeakPassword(String password) throws Exception {
            String body = "{\"email\":\"chien@habitarena.vn\",\"password\":\"%s\",\"displayName\":\"Chiến\"}"
                    .formatted(password);
            expectError(postJson("/api/v1/auth/register", body), 400, "VALIDATION_ERROR")
                    .andExpect(jsonPath("$.error.details[0].field").value("password"));
        }

        @Test
        void refreshWithoutToken() throws Exception {
            expectError(postJson("/api/v1/auth/refresh", "{}"), 400, "VALIDATION_ERROR")
                    .andExpect(jsonPath("$.error.details[0].field").value("refreshToken"));
        }

        @Test
        void wrongContentType() throws Exception {
            expectError(mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.TEXT_PLAIN)
                    .content("email=chien@habitarena.vn")), 415, "VALIDATION_ERROR");
        }

        @Test
        void wrongHttpMethod() throws Exception {
            expectError(mockMvc.perform(get("/api/v1/auth/login")), 405, "VALIDATION_ERROR");
        }

        @ParameterizedTest
        @ValueSource(strings = {"page=-1", "size=0", "size=101", "role=ADMIN", "role=CHALLENGE_HOST"})
        void adminListWithInvalidQuery(String query) throws Exception {
            String[] kv = query.split("=");
            expectError(mockMvc.perform(get("/api/v1/admin/users").param(kv[0], kv[1])
                    .header("Authorization", "Bearer " + TestJwt.admin())), 400, "VALIDATION_ERROR")
                    .andExpect(jsonPath("$.error.details[0].field").value(kv[0]));
        }

        @Test
        void adminChangeRoleWithNonNumericUserId() throws Exception {
            expectError(mockMvc.perform(patch("/api/v1/admin/users/abc/role")
                    .header("Authorization", "Bearer " + TestJwt.admin())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"role\":\"MEMBER\"}")), 400, "VALIDATION_ERROR")
                    .andExpect(jsonPath("$.error.details[0].field").value("userId"));
        }

        @Test
        void adminChangeRoleWithoutRole() throws Exception {
            expectError(mockMvc.perform(patch("/api/v1/admin/users/5/role")
                    .header("Authorization", "Bearer " + TestJwt.admin())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{}")), 400, "VALIDATION_ERROR")
                    .andExpect(jsonPath("$.error.details[0].field").value("role"));
        }
    }

    private ResultActions logout(String token) throws Exception {
        MockHttpServletRequestBuilder request = logoutRequest();
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return mockMvc.perform(request);
    }

    private static MockHttpServletRequestBuilder logoutRequest() {
        return post("/api/v1/auth/logout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"refreshToken\":\"some-refresh-token\"}");
    }

    private ResultActions postJson(String path, String body) throws Exception {
        return mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    /** Mọi lỗi dùng chung một dạng ErrorResponse: success=false, mã lỗi, thông điệp, correlationId. */
    private static ResultActions expectError(ResultActions result, int status, String code) throws Exception {
        return result
                .andExpect(status().is(status))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value(code))
                .andExpect(jsonPath("$.error.message").isNotEmpty())
                .andExpect(jsonPath("$.meta.correlationId").isNotEmpty())
                .andExpect(jsonPath("$.meta.timestampUtc").isNotEmpty());
    }
}
