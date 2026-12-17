package com.habitarena.auth.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.habitarena.auth.MySqlContainerConfig;
import com.habitarena.auth.entity.RoleName;
import com.habitarena.auth.repository.RoleRepository;
import com.habitarena.auth.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * T019: API quản trị người dùng chỉ dành cho SYSTEM_ADMIN, chạy trên MySQL thật.
 * Máy không có Docker thì test tự bỏ qua.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(MySqlContainerConfig.class)
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("it")
class AdminUserApiIntegrationTest {

    private static final String PASSWORD = "Habit2026";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private RoleRepository roleRepository;

    private String adminToken;
    private Long adminId;
    private String memberToken;
    private Long memberId;
    private String memberEmail;
    private String memberRefreshToken;

    @BeforeEach
    void createAdminAndMember() throws Exception {
        String adminEmail = uniqueEmail("admin");
        register(adminEmail, "Quản trị viên");
        // Chưa có API tạo admin đầu tiên: nâng quyền trực tiếp trong DB như cách làm khi triển khai
        var admin = userRepository.findByEmail(adminEmail).orElseThrow();
        admin.changeRole(roleRepository.findByName(RoleName.SYSTEM_ADMIN).orElseThrow());
        userRepository.saveAndFlush(admin);
        JsonNode adminLogin = login(adminEmail);
        adminToken = adminLogin.at("/data/accessToken").asText();
        adminId = adminLogin.at("/data/user/id").asLong();
        assertThat(adminLogin.at("/data/user/role").asText()).isEqualTo("SYSTEM_ADMIN");

        memberEmail = uniqueEmail("member");
        JsonNode member = register(memberEmail, "Thành viên");
        memberToken = member.at("/data/accessToken").asText();
        memberRefreshToken = member.at("/data/refreshToken").asText();
        memberId = member.at("/data/user/id").asLong();
    }

    @Test
    void memberCannotListUsers() throws Exception {
        mockMvc.perform(get("/api/v1/admin/users").header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    @Test
    void memberCannotChangeRoles() throws Exception {
        changeRole(memberToken, memberId, "SYSTEM_ADMIN")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
        assertThat(roleOf(memberId)).isEqualTo(RoleName.MEMBER);
    }

    @Test
    void adminListsUsersWithPaging() throws Exception {
        mockMvc.perform(get("/api/v1/admin/users").param("size", "1")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.meta.page").value(0))
                .andExpect(jsonPath("$.meta.size").value(1))
                .andExpect(jsonPath("$.meta.totalElements").isNumber())
                .andExpect(jsonPath("$.meta.totalPages").isNumber())
                .andExpect(jsonPath("$.meta.correlationId").isNotEmpty());
    }

    @Test
    void adminFiltersByEmailAndRole() throws Exception {
        mockMvc.perform(get("/api/v1/admin/users").param("email", memberEmail.substring(0, 20).toUpperCase())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.totalElements").value(1))
                .andExpect(jsonPath("$.data[0].id").value(memberId))
                .andExpect(jsonPath("$.data[0].email").value(memberEmail))
                .andExpect(jsonPath("$.data[0].role").value("MEMBER"))
                .andExpect(jsonPath("$.data[0].displayName").value("Thành viên"))
                .andExpect(jsonPath("$.data[0].active").value(true))
                .andExpect(jsonPath("$.data[0].createdAt").isNotEmpty())
                // Không bao giờ trả mật khẩu
                .andExpect(jsonPath("$.data[0].passwordHash").doesNotExist());

        mockMvc.perform(get("/api/v1/admin/users").param("role", "SYSTEM_ADMIN").param("size", "100")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id == " + adminId + ")]").exists())
                .andExpect(jsonPath("$.data[?(@.id == " + memberId + ")]").doesNotExist());
    }

    @Test
    void adminPromotesMemberAndNewRoleAppearsAfterRefresh() throws Exception {
        changeRole(adminToken, memberId, "SYSTEM_ADMIN")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(memberId))
                .andExpect(jsonPath("$.data.role").value("SYSTEM_ADMIN"));
        assertThat(roleOf(memberId)).isEqualTo(RoleName.SYSTEM_ADMIN);

        // Access token cũ vẫn mang MEMBER cho đến khi hết hạn; refresh cấp token với vai trò mới
        JsonNode refreshed = body(mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("refreshToken", memberRefreshToken))))
                .andExpect(status().isOk()));
        assertThat(refreshed.at("/data/user/role").asText()).isEqualTo("SYSTEM_ADMIN");
        mockMvc.perform(get("/api/v1/admin/users")
                        .header("Authorization", "Bearer " + refreshed.at("/data/accessToken").asText()))
                .andExpect(status().isOk());
    }

    @Test
    void adminCannotChangeOwnRole() throws Exception {
        changeRole(adminToken, adminId, "MEMBER")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CANNOT_CHANGE_OWN_ROLE"));
        assertThat(roleOf(adminId)).isEqualTo(RoleName.SYSTEM_ADMIN);
    }

    @Test
    void changingRoleOfUnknownUserReturns404() throws Exception {
        changeRole(adminToken, 999_999_999L, "SYSTEM_ADMIN")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void removedChallengeHostRoleIsRejected() throws Exception {
        // CHALLENGE_HOST đã bỏ theo ADR-0002 → không parse được thành RoleName
        changeRole(adminToken, memberId, "CHALLENGE_HOST")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    private ResultActions changeRole(String token, Long userId, String role) throws Exception {
        return mockMvc.perform(patch("/api/v1/admin/users/{id}/role", userId)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("role", role))));
    }

    private RoleName roleOf(Long userId) {
        return userRepository.findWithRoleById(userId).orElseThrow().getRole().getName();
    }

    private JsonNode register(String email, String displayName) throws Exception {
        return body(mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", PASSWORD, "displayName", displayName))))
                .andExpect(status().isCreated()));
    }

    private JsonNode login(String email) throws Exception {
        return body(mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", PASSWORD))))
                .andExpect(status().isOk()));
    }

    private JsonNode body(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private String json(Map<String, String> values) throws Exception {
        return objectMapper.writeValueAsString(values);
    }

    private static String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@habitarena.vn";
    }
}
