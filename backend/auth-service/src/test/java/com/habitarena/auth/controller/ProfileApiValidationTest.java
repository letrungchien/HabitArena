package com.habitarena.auth.controller;

import com.habitarena.auth.dto.request.UpdateProfileRequest;
import com.habitarena.auth.dto.response.ProfileResponse;
import com.habitarena.auth.entity.PrivacyLevel;
import com.habitarena.auth.exception.BusinessException;
import com.habitarena.auth.exception.ErrorCode;
import com.habitarena.auth.service.AdminUserService;
import com.habitarena.auth.service.AuthService;
import com.habitarena.auth.service.ProfileService;
import com.habitarena.auth.service.ReminderCandidateService;
import com.habitarena.auth.support.TestJwt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * T024: API hồ sơ ở tầng web (không cần MySQL).
 * - Hồ sơ đọc/sửa luôn là của người trong JWT, client không chọn được userId.
 * - Dữ liệu sai trả 400 VALIDATION_ERROR kèm đúng tên trường để UI hiện lỗi dưới ô nhập.
 * TestJwt.member() mang userId = 101.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProfileApiValidationTest {

    private static final String ME = "/api/v1/profile/me";
    private static final long TOKEN_USER_ID = 101L;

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

    // ---------------------------------------------------------------- Chỉ hồ sơ của chính mình

    @Test
    void getUsesUserIdFromToken() throws Exception {
        when(profileService.getMyProfile(TOKEN_USER_ID)).thenReturn(sampleProfile());

        mockMvc.perform(get(ME).header("Authorization", "Bearer " + TestJwt.member()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.userId").value(101))
                .andExpect(jsonPath("$.data.email").value("chien@habitarena.vn"))
                .andExpect(jsonPath("$.data.role").value("MEMBER"))
                .andExpect(jsonPath("$.data.timezoneIana").value("Asia/Ho_Chi_Minh"))
                .andExpect(jsonPath("$.data.privacyLevel").value("FRIENDS"))
                .andExpect(jsonPath("$.meta.correlationId").exists());
    }

    @Test
    void userIdInBodyIsIgnoredAndTokenUserIsUpdated() throws Exception {
        when(profileService.updateMyProfile(anyLong(), any())).thenReturn(sampleProfile());

        // Kẻ xấu cố gửi userId của người khác trong body: bị bỏ qua, chỉ hồ sơ trong token được sửa
        putProfile(TestJwt.member(), """
                {"userId": 999, "displayName": "Lê Trung Chiến", "timezoneIana": "Asia/Tokyo",
                 "reminderEnabled": true, "reminderHour": 7, "privacyLevel": "PRIVATE"}
                """).andExpect(status().isOk());

        ArgumentCaptor<UpdateProfileRequest> body = ArgumentCaptor.forClass(UpdateProfileRequest.class);
        verify(profileService).updateMyProfile(eq(TOKEN_USER_ID), body.capture());
        assertThat(body.getValue().timezoneIana()).isEqualTo("Asia/Tokyo");
        assertThat(body.getValue().privacyLevel()).isEqualTo(PrivacyLevel.PRIVATE);
    }

    @Test
    void thereIsNoEndpointToReadOrEditAnotherUsersProfile() throws Exception {
        String token = "Bearer " + TestJwt.member();
        mockMvc.perform(get("/api/v1/profile/999").header("Authorization", token))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/v1/profile/999").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(validBody()))
                .andExpect(status().isNotFound());
        verifyNoInteractions(profileService);
    }

    @Test
    void anonymousCannotReadOrUpdate() throws Exception {
        mockMvc.perform(get(ME))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
        mockMvc.perform(put(ME).contentType(MediaType.APPLICATION_JSON).content(validBody()))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(profileService);
    }

    @Test
    void expiredTokenGetsTokenExpired() throws Exception {
        mockMvc.perform(get(ME).header("Authorization", "Bearer " + TestJwt.expired()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("TOKEN_EXPIRED"));
    }

    @Test
    void patchIsNotSupported() throws Exception {
        mockMvc.perform(patch(ME).header("Authorization", "Bearer " + TestJwt.member())
                        .contentType(MediaType.APPLICATION_JSON).content(validBody()))
                .andExpect(status().isMethodNotAllowed());
    }

    // ---------------------------------------------------------------- Kiểm tra dữ liệu nhập

    @ParameterizedTest(name = "{0} = {1}")
    @CsvSource(delimiter = '|', value = {
            "displayName  | ''",
            "displayName  | '\"A\"'",
            "displayName  | '\"   \"'",
            "displayName  | null",
            "timezoneIana | ''",
            "timezoneIana | null",
            "reminderEnabled | null",
            "reminderHour | -1",
            "reminderHour | 24",
            "reminderHour | null",
            "privacyLevel | null",
            "avatarUrl    | '\"javascript:alert(1)\"'",
            "avatarUrl    | '\"ftp://example.com/a.png\"'",
            "avatarUrl    | '\"anh-dai-dien.png\"'",
    })
    void invalidFieldReturns400WithFieldName(String field, String jsonValue) throws Exception {
        putProfile(TestJwt.member(), bodyWith(field, jsonValue))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.details[?(@.field == '" + field + "')]").exists());
        verifyNoInteractions(profileService);
    }

    @Test
    void tooLongDisplayNameAndAvatarAreRejected() throws Exception {
        putProfile(TestJwt.member(), bodyWith("displayName", "\"" + "a".repeat(101) + "\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[0].field").value("displayName"));
        putProfile(TestJwt.member(), bodyWith("avatarUrl", "\"https://cdn.habitarena.vn/" + "a".repeat(480) + "\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[0].field").value("avatarUrl"));
    }

    @Test
    void unknownPrivacyLevelListsAllowedValues() throws Exception {
        putProfile(TestJwt.member(), bodyWith("privacyLevel", "\"SECRET\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.error.details[0].field").value("privacyLevel"))
                .andExpect(jsonPath("$.error.details[0].message")
                        .value("chỉ nhận một trong các giá trị: PUBLIC, FRIENDS, PRIVATE"));
    }

    @Test
    void wrongTypeForReminderHourNamesTheField() throws Exception {
        putProfile(TestJwt.member(), bodyWith("reminderHour", "\"chín giờ\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[0].field").value("reminderHour"));
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        putProfile(TestJwt.member(), "{ not json")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void invalidTimezoneFromServiceReturnsInvalidTimezone() throws Exception {
        when(profileService.updateMyProfile(anyLong(), any()))
                .thenThrow(new BusinessException(ErrorCode.INVALID_TIMEZONE));

        putProfile(TestJwt.member(), bodyWith("timezoneIana", "\"GMT+7\""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_TIMEZONE"))
                .andExpect(jsonPath("$.error.message").value("Múi giờ không hợp lệ."));
    }

    @Test
    void emptyAvatarIsAllowed() throws Exception {
        when(profileService.updateMyProfile(anyLong(), any())).thenReturn(sampleProfile());
        putProfile(TestJwt.member(), bodyWith("avatarUrl", "\"\"")).andExpect(status().isOk());
        putProfile(TestJwt.member(), bodyWith("avatarUrl", "null")).andExpect(status().isOk());
    }

    // ---------------------------------------------------------------- Hỗ trợ

    private ResultActions putProfile(String token, String json) throws Exception {
        return mockMvc.perform(put(ME).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static String validBody() {
        return bodyWith(null, null);
    }

    /** Body hợp lệ, thay một trường bằng giá trị JSON cho sẵn ('' = bỏ hẳn trường đó). */
    private static String bodyWith(String field, String jsonValue) {
        var values = new java.util.LinkedHashMap<String, String>();
        values.put("displayName", "\"Lê Trung Chiến\"");
        values.put("avatarUrl", "\"https://cdn.habitarena.vn/avatar/101.png\"");
        values.put("timezoneIana", "\"Asia/Ho_Chi_Minh\"");
        values.put("reminderEnabled", "true");
        values.put("reminderHour", "21");
        values.put("privacyLevel", "\"FRIENDS\"");
        if (field != null) {
            if (jsonValue == null || jsonValue.isEmpty()) {
                values.remove(field);
            } else {
                values.put(field, jsonValue);
            }
        }
        StringBuilder json = new StringBuilder("{");
        values.forEach((k, v) -> json.append(json.length() > 1 ? "," : "").append('"').append(k).append("\":").append(v));
        return json.append('}').toString();
    }

    private static ProfileResponse sampleProfile() {
        return new ProfileResponse(TOKEN_USER_ID, "chien@habitarena.vn", "MEMBER", "Lê Trung Chiến", null,
                "Asia/Ho_Chi_Minh", true, 21, PrivacyLevel.FRIENDS, Instant.parse("2026-12-17T02:00:00Z"));
    }
}
