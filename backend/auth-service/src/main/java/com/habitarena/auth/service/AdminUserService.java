package com.habitarena.auth.service;

import com.habitarena.auth.config.CacheConfig;
import com.habitarena.auth.dto.response.AdminUser;
import com.habitarena.auth.entity.Role;
import com.habitarena.auth.entity.RoleName;
import com.habitarena.auth.entity.User;
import com.habitarena.auth.entity.UserProfile;
import com.habitarena.auth.exception.BusinessException;
import com.habitarena.auth.exception.ErrorCode;
import com.habitarena.auth.exception.ResourceNotFoundException;
import com.habitarena.auth.repository.RoleRepository;
import com.habitarena.auth.repository.UserProfileRepository;
import com.habitarena.auth.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Quản trị người dùng (chỉ SYSTEM_ADMIN gọi được, kiểm tra ở SecurityConfig và @PreAuthorize).
 * Đổi vai trò có hiệu lực ở lần cấp token kế tiếp: access token cũ còn sống tối đa 15 phút.
 */
@Service
public class AdminUserService {

    private static final Logger log = LoggerFactory.getLogger(AdminUserService.class);

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserProfileRepository profileRepository;

    public AdminUserService(UserRepository userRepository, RoleRepository roleRepository,
                            UserProfileRepository profileRepository) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.profileRepository = profileRepository;
    }

    /** Danh sách người dùng, mới nhất trước. email: tìm theo một phần email; role: lọc theo vai trò. */
    @Transactional(readOnly = true)
    public Page<AdminUser> listUsers(String email, RoleName role, int page, int size) {
        String emailPart = StringUtils.hasText(email) ? email.trim().toLowerCase(Locale.ROOT) : null;
        Page<User> users = userRepository.search(emailPart, role,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id")));

        Map<Long, String> displayNames = profileRepository
                .findByUserIdIn(users.map(User::getId).getContent()).stream()
                .collect(Collectors.toMap(p -> p.getUser().getId(), UserProfile::getDisplayName));
        return users.map(user -> toAdminUser(user, displayNames.getOrDefault(user.getId(), user.getEmail())));
    }

    /**
     * Đổi vai trò giữa MEMBER và SYSTEM_ADMIN. Admin không tự đổi vai trò của mình (409 CANNOT_CHANGE_OWN_ROLE),
     * để hệ thống không bị mất quản trị viên cuối cùng do thao tác nhầm.
     * Hồ sơ trong cache có chứa vai trò nên cũng phải xoá.
     */
    @CacheEvict(cacheNames = CacheConfig.PROFILE, key = "#userId")
    @Transactional
    public AdminUser changeRole(Long currentAdminId, Long userId, RoleName newRole) {
        if (currentAdminId.equals(userId)) {
            throw new BusinessException(ErrorCode.CANNOT_CHANGE_OWN_ROLE);
        }
        User user = userRepository.findWithRoleById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng."));
        if (user.getRole().getName() != newRole) {
            Role role = roleRepository.findByName(newRole)
                    .orElseThrow(() -> new IllegalStateException("Role " + newRole + " chưa được seed"));
            user.changeRole(role);
            log.info("Admin id={} changed role of user id={} to {}", currentAdminId, userId, newRole);
        }
        String displayName = profileRepository.findByUserId(userId)
                .map(UserProfile::getDisplayName).orElse(user.getEmail());
        return toAdminUser(user, displayName);
    }

    private static AdminUser toAdminUser(User user, String displayName) {
        return new AdminUser(user.getId(), user.getEmail(), user.getRole().getName().name(), displayName,
                user.isActive(), user.getCreatedAt());
    }
}
