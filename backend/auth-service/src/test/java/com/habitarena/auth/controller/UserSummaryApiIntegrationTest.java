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

import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.LongStream;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** T051: API nội bộ lấy tên hiển thị cho bảng xếp hạng, trên MySQL thật. Không có Docker thì tự bỏ qua. */
@SpringBootTest(properties = "habitarena.internal.token=test-internal-token")
@AutoConfigureMockMvc
@Import(MySqlContainerConfig.class)
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("it")
@Transactional
class UserSummaryApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private UserProfileRepository profileRepository;
    @Autowired
    private RoleRepository roleRepository;

    @Test
    void returnsOnlyPublicFieldsOfRequestedUsers() throws Exception {
        long minhAnh = saveUser("Minh Anh", "https://example.com/a.png");
        long nam = saveUser("Hoàng Nam", null);
        saveUser("Không được hỏi", null);

        summaries(minhAnh + "," + nam + ",999999999").andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].userId", containsInAnyOrder((int) minhAnh, (int) nam)))
                .andExpect(jsonPath("$.data[*].displayName", containsInAnyOrder("Minh Anh", "Hoàng Nam")))
                .andExpect(jsonPath("$.data[?(@.userId == " + minhAnh + ")]", containsInAnyOrder(Map.of(
                        "userId", (int) minhAnh, "displayName", "Minh Anh",
                        "avatarUrl", "https://example.com/a.png"))));
    }

    @Test
    void requiresInternalTokenAndReasonableIds() throws Exception {
        mockMvc.perform(get("/internal/users/summaries").param("ids", "1")).andExpect(status().isForbidden());
        summaries("abc").andExpect(status().isBadRequest());
        summaries(ids(201)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        summaries(ids(200)).andExpect(status().isOk()).andExpect(jsonPath("$.data", hasSize(0)));
    }

    /** Id lớn để không trùng người dùng có thật trong database của test. */
    private static String ids(int count) {
        return LongStream.range(0, count).mapToObj(i -> String.valueOf(900_000_000 + i))
                .collect(Collectors.joining(","));
    }

    private ResultActions summaries(String ids) throws Exception {
        return mockMvc.perform(get("/internal/users/summaries").param("ids", ids)
                .header("X-Internal-Token", "test-internal-token"));
    }

    private long saveUser(String displayName, String avatarUrl) {
        User user = userRepository.saveAndFlush(new User(roleRepository.findByName(RoleName.MEMBER).orElseThrow(),
                UUID.randomUUID() + "@habitarena.vn", "x"));
        UserProfile profile = new UserProfile(user, displayName, null);
        profile.update(displayName, avatarUrl, UserProfile.DEFAULT_TIMEZONE, true, 21, PrivacyLevel.FRIENDS);
        profileRepository.saveAndFlush(profile);
        return user.getId();
    }
}
