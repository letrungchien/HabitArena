package com.habitarena.auth.controller;

import com.habitarena.auth.MySqlContainerConfig;
import com.habitarena.auth.entity.PrivacyLevel;
import com.habitarena.auth.entity.RoleName;
import com.habitarena.auth.entity.User;
import com.habitarena.auth.entity.UserProfile;
import com.habitarena.auth.repository.RoleRepository;
import com.habitarena.auth.repository.UserProfileRepository;
import com.habitarena.auth.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** T046: API nội bộ tìm người dùng tới giờ nhắc, trên MySQL thật. Không có Docker thì tự bỏ qua. */
@SpringBootTest(properties = "habitarena.internal.token=test-internal-token")
@AutoConfigureMockMvc
@Import(MySqlContainerConfig.class)
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("it")
@Transactional
class ReminderCandidateApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private UserProfileRepository profileRepository;
    @Autowired
    private RoleRepository roleRepository;

    @Test
    void returnsOnlyActiveUsersWhoseLocalHourIsTheirReminderHour() throws Exception {
        long vietnam = saveUser("Asia/Ho_Chi_Minh", true, 21, true);
        long london = saveUser("Europe/London", true, 14, true);
        saveUser("Asia/Ho_Chi_Minh", true, 20, true);
        saveUser("Asia/Ho_Chi_Minh", false, 21, true);
        saveUser("Asia/Ho_Chi_Minh", true, 21, false);
        saveUser("Asia/Tokyo", true, 21, true);

        candidates("2026-12-28T14:00:00Z").andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].userId", containsInAnyOrder((int) vietnam, (int) london)))
                .andExpect(jsonPath("$.data[*].timezoneIana",
                        containsInAnyOrder("Asia/Ho_Chi_Minh", "Europe/London")));
    }

    @Test
    void halfHourTimezoneMatchesOnlyAfterItsHourStarts() throws Exception {
        long india = saveUser("Asia/Kolkata", true, 21, true);
        candidates("2026-12-28T15:00:00Z").andExpect(jsonPath("$.data", empty()));
        candidates("2026-12-28T15:30:00Z").andExpect(jsonPath("$.data[*].userId", containsInAnyOrder((int) india)));
        candidates("2026-12-28T16:30:00Z").andExpect(jsonPath("$.data", empty()));
    }

    @Test
    void followsDaylightSavingTime() throws Exception {
        long newYork = saveUser("America/New_York", true, 21, true);
        // Mùa đông UTC-5, mùa hè UTC-4
        candidates("2027-01-10T02:00:00Z").andExpect(jsonPath("$.data[*].userId", containsInAnyOrder((int) newYork)));
        candidates("2027-07-10T02:00:00Z").andExpect(jsonPath("$.data", empty()));
        candidates("2027-07-10T01:00:00Z").andExpect(jsonPath("$.data[*].userId", containsInAnyOrder((int) newYork)));
    }

    @Test
    void requiresInternalTokenAndValidTime() throws Exception {
        mockMvc.perform(get("/internal/users/reminder-candidates").param("at", "2026-12-28T14:00:00Z"))
                .andExpect(status().is4xxClientError());
        candidates("abc").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    private ResultActions candidates(String at) throws Exception {
        return mockMvc.perform(get("/internal/users/reminder-candidates").param("at", at)
                .header("X-Internal-Token", "test-internal-token"));
    }

    private long saveUser(String timezone, boolean reminderEnabled, int reminderHour, boolean active) {
        User user = new User(roleRepository.findByName(RoleName.MEMBER).orElseThrow(),
                UUID.randomUUID() + "@habitarena.vn", "x");
        user.setActive(active);
        userRepository.saveAndFlush(user);
        UserProfile profile = new UserProfile(user, "Test", timezone);
        profile.update("Test", null, timezone, reminderEnabled, reminderHour, PrivacyLevel.FRIENDS);
        profileRepository.saveAndFlush(profile);
        return user.getId();
    }
}
