package com.habitarena.auth.service;

import com.habitarena.auth.config.CacheConfig;
import com.habitarena.auth.dto.request.UpdateProfileRequest;
import com.habitarena.auth.dto.response.ProfileResponse;
import com.habitarena.auth.dto.response.PublicUser;
import com.habitarena.auth.entity.UserProfile;
import com.habitarena.auth.exception.ResourceNotFoundException;
import com.habitarena.auth.repository.UserProfileRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Collection;
import java.util.List;

/**
 * Xem và cập nhật hồ sơ (US-03.1, US-03.2). Các hàm về hồ sơ nhận userId lấy từ JWT của người đang đăng nhập,
 * không bao giờ từ dữ liệu client gửi, nên không có cách nào đọc hay sửa hồ sơ người khác qua đây.
 * Riêng getSummaries chỉ phục vụ API nội bộ và chỉ trả tên hiển thị, avatar.
 */
@Service
public class ProfileService {

    private final UserProfileRepository profileRepository;

    public ProfileService(UserProfileRepository profileRepository) {
        this.profileRepository = profileRepository;
    }

    /** Người dùng không tồn tại thì không có trong kết quả. */
    @Transactional(readOnly = true)
    public List<PublicUser> getSummaries(Collection<Long> userIds) {
        return profileRepository.findSummaries(userIds);
    }

    @Cacheable(cacheNames = CacheConfig.PROFILE, key = "#currentUserId")
    @Transactional(readOnly = true)
    public ProfileResponse getMyProfile(Long currentUserId) {
        return ProfileResponse.from(findProfile(currentUserId));
    }

    /**
     * Ghi đè toàn bộ trường sửa được. Múi giờ mới có hiệu lực ngay từ request kế tiếp vì các service
     * khác luôn đọc múi giờ từ hồ sơ này.
     */
    @CacheEvict(cacheNames = CacheConfig.PROFILE, key = "#currentUserId")
    @Transactional
    public ProfileResponse updateMyProfile(Long currentUserId, UpdateProfileRequest request) {
        String timezone = Timezones.requireValid(request.timezoneIana());
        UserProfile profile = findProfile(currentUserId);
        profile.update(
                request.displayName().trim(),
                StringUtils.hasText(request.avatarUrl()) ? request.avatarUrl().trim() : null,
                timezone,
                request.reminderEnabled(),
                request.reminderHour(),
                request.privacyLevel());
        // flush để updated_at được ghi và trả về đúng giá trị mới
        return ProfileResponse.from(profileRepository.saveAndFlush(profile));
    }

    private UserProfile findProfile(Long userId) {
        return profileRepository.findWithUserByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ người dùng."));
    }
}
