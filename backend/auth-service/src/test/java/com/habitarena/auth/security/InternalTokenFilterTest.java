package com.habitarena.auth.security;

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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class InternalTokenFilterTest {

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

    @Test
    void rejectsInternalCallWithoutToken() throws Exception {
        mockMvc.perform(get("/internal/anything"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    @Test
    void rejectsInternalCallWithWrongToken() throws Exception {
        mockMvc.perform(get("/internal/anything").header(InternalTokenFilter.HEADER, "wrong"))
                .andExpect(status().isForbidden());
    }

    @Test
    void letsInternalCallWithValidTokenThrough() throws Exception {
        // Token đúng → qua filter; chưa có endpoint nên Spring trả 404 thay vì 403
        mockMvc.perform(get("/internal/anything").header(InternalTokenFilter.HEADER, "test-internal-token"))
                .andExpect(status().isNotFound());
    }
}
