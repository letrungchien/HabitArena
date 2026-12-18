package com.habitarena.auth.service;

import com.habitarena.auth.config.JwtProperties;
import com.habitarena.auth.dto.request.LoginRequest;
import com.habitarena.auth.dto.request.RegisterRequest;
import com.habitarena.auth.dto.response.AuthTokensResponse;
import com.habitarena.auth.dto.response.UserSummary;
import com.habitarena.auth.entity.RefreshToken;
import com.habitarena.auth.entity.Role;
import com.habitarena.auth.entity.RoleName;
import com.habitarena.auth.entity.User;
import com.habitarena.auth.entity.UserProfile;
import com.habitarena.auth.exception.BusinessException;
import com.habitarena.auth.exception.ErrorCode;
import com.habitarena.auth.repository.RefreshTokenRepository;
import com.habitarena.auth.repository.RoleRepository;
import com.habitarena.auth.repository.UserProfileRepository;
import com.habitarena.auth.repository.UserRepository;
import com.habitarena.auth.security.JwtService;
import com.habitarena.auth.security.RefreshTokenGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;

/**
 * Nghiệp vụ xác thực: đăng ký, đăng nhập, làm mới token (xoay vòng) và đăng xuất.
 * Không log mật khẩu, token hay email đầy đủ (T003 mục 9.1).
 */
@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserProfileRepository profileRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenGenerator refreshTokenGenerator;
    private final JwtProperties jwtProperties;
    private final Clock clock;
    /** Hash giả để so sánh khi email không tồn tại, tránh lộ email có/không qua thời gian phản hồi. */
    private final String dummyPasswordHash;

    public AuthService(UserRepository userRepository, RoleRepository roleRepository,
                       UserProfileRepository profileRepository, RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder, JwtService jwtService,
                       RefreshTokenGenerator refreshTokenGenerator, JwtProperties jwtProperties, Clock clock) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.profileRepository = profileRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokenGenerator = refreshTokenGenerator;
        this.jwtProperties = jwtProperties;
        this.clock = clock;
        this.dummyPasswordHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    /** Đăng ký tài khoản MEMBER, tạo hồ sơ và trả luôn cặp token (201). */
    @Transactional
    public AuthTokensResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        String timezone = resolveTimezone(request.timezoneIana());
        if (userRepository.existsByEmail(email)) {
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }
        Role member = roleRepository.findByName(RoleName.MEMBER)
                .orElseThrow(() -> new IllegalStateException("Role MEMBER chưa được seed (migration V2)"));

        User user;
        UserProfile profile;
        try {
            user = userRepository.saveAndFlush(new User(member, email, passwordEncoder.encode(request.password())));
            profile = profileRepository.save(new UserProfile(user, request.displayName().trim(), timezone));
        } catch (DataIntegrityViolationException e) {
            // Hai request đăng ký cùng email cùng lúc: UNIQUE(email) chặn request thứ hai
            throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
        }
        log.info("Registered user id={}", user.getId());
        return issueTokens(user, profile);
    }

    /** Đăng nhập bằng email + mật khẩu. Sai → 401 INVALID_CREDENTIALS, bị khoá → 403 ACCOUNT_DISABLED. */
    @Transactional
    public AuthTokensResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());
        User user = userRepository.findByEmail(email).orElse(null);
        String hash = user != null ? user.getPasswordHash() : dummyPasswordHash;
        boolean passwordMatches = passwordEncoder.matches(request.password(), hash);
        if (user == null || !passwordMatches) {
            throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
        }
        if (!user.isActive()) {
            throw new BusinessException(ErrorCode.ACCOUNT_DISABLED);
        }
        return issueTokens(user, profileOf(user));
    }

    /**
     * Đổi refresh token lấy cặp token mới. Token cũ bị thu hồi ngay (rotation): dùng lại token cũ
     * sẽ nhận 401 INVALID_REFRESH_TOKEN.
     */
    @Transactional
    public AuthTokensResponse refresh(String rawRefreshToken) {
        RefreshToken stored = refreshTokenRepository.findByTokenHash(refreshTokenGenerator.hash(rawRefreshToken))
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN));
        if (!stored.isUsableAt(clock.instant())) {
            throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
        }
        User user = stored.getUser();
        if (!user.isActive()) {
            throw new BusinessException(ErrorCode.ACCOUNT_DISABLED);
        }
        stored.revoke();
        return issueTokens(user, profileOf(user));
    }

    /** Thu hồi refresh token của chính người dùng đang đăng nhập. Gọi lại nhiều lần vẫn trả 204. */
    @Transactional
    public void logout(Long currentUserId, String rawRefreshToken) {
        refreshTokenRepository.findByTokenHash(refreshTokenGenerator.hash(rawRefreshToken))
                .filter(token -> token.getUser().getId().equals(currentUserId))
                .ifPresent(RefreshToken::revoke);
    }

    private AuthTokensResponse issueTokens(User user, UserProfile profile) {
        // profile null chỉ khi dữ liệu thiếu hồ sơ: vẫn cho đăng nhập với giá trị mặc định
        String displayName = profile != null ? profile.getDisplayName() : user.getEmail();
        String timezone = profile != null ? profile.getTimezoneIana() : UserProfile.DEFAULT_TIMEZONE;
        String accessToken = jwtService.createAccessToken(user, timezone);
        String refreshToken = refreshTokenGenerator.generate();
        Instant refreshExpiresAt = clock.instant().plus(jwtProperties.refreshTokenExpiration());
        refreshTokenRepository.save(new RefreshToken(user, refreshTokenGenerator.hash(refreshToken), refreshExpiresAt));

        UserSummary summary = new UserSummary(user.getId(), user.getEmail(), user.getRole().getName().name(), displayName);
        return new AuthTokensResponse(accessToken, refreshToken, AuthTokensResponse.BEARER,
                jwtService.accessTokenExpiresInSeconds(), jwtProperties.refreshTokenExpiration().toSeconds(), summary);
    }

    private UserProfile profileOf(User user) {
        return profileRepository.findByUserId(user.getId()).orElse(null);
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static String resolveTimezone(String timezoneIana) {
        if (!StringUtils.hasText(timezoneIana)) {
            return UserProfile.DEFAULT_TIMEZONE;
        }
        return Timezones.requireValid(timezoneIana);
    }
}
