package com.habitarena.auth.repository;

import com.habitarena.auth.MySqlContainerConfig;
import com.habitarena.auth.entity.RefreshToken;
import com.habitarena.auth.entity.RoleName;
import com.habitarena.auth.entity.User;
import com.habitarena.auth.entity.UserProfile;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Chạy Flyway trên MySQL thật rồi để Hibernate validate entity với bảng.
 * Máy không có Docker thì test tự bỏ qua (CI GitHub Actions có Docker nên luôn chạy).
 */
@SpringBootTest
@Import(MySqlContainerConfig.class)
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("it")
@Transactional
class AuthSchemaMigrationTest {

    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private UserProfileRepository profileRepository;
    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Test
    void seedsThreeRoles() {
        assertThat(roleRepository.findAll())
                .extracting(r -> r.getName())
                .containsExactlyInAnyOrder(RoleName.MEMBER, RoleName.CHALLENGE_HOST, RoleName.SYSTEM_ADMIN);
    }

    @Test
    void savesUserWithProfileAndRefreshToken() {
        var member = roleRepository.findByName(RoleName.MEMBER).orElseThrow();
        User user = userRepository.saveAndFlush(new User(member, "chien@habitarena.vn", "$2a$10$hash"));
        profileRepository.saveAndFlush(new UserProfile(user, "Lê Trung Chiến", null));
        refreshTokenRepository.saveAndFlush(
                new RefreshToken(user, "sha256-hash", Instant.now().plus(7, ChronoUnit.DAYS)));

        UserProfile profile = profileRepository.findByUserId(user.getId()).orElseThrow();
        assertThat(profile.getTimezoneIana()).isEqualTo("Asia/Ho_Chi_Minh");
        assertThat(profile.getReminderHour()).isEqualTo(21);
        assertThat(userRepository.findByEmail("chien@habitarena.vn")).isPresent();
        assertThat(refreshTokenRepository.findByTokenHash("sha256-hash")).isPresent();
    }

    @Test
    void emailMustBeUnique() {
        var member = roleRepository.findByName(RoleName.MEMBER).orElseThrow();
        userRepository.saveAndFlush(new User(member, "dup@habitarena.vn", "x"));
        assertThatThrownBy(() -> userRepository.saveAndFlush(new User(member, "dup@habitarena.vn", "y")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
