package com.habitarena.challenge.security;

import com.habitarena.challenge.exception.BusinessException;
import com.habitarena.challenge.exception.ErrorCode;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Kiểm tra quyền trên từng tài nguyên (T019). Vai trò tài khoản chỉ có MEMBER và SYSTEM_ADMIN;
 * còn "ai được sửa cái gì" là quyền sở hữu, kiểm tra trong service sau khi đã đọc tài nguyên từ DB.
 * userId luôn lấy từ JWT, không bao giờ tin userId client gửi lên.
 *
 * Ví dụ: chỉ host của chính thử thách đó mới sửa, hủy hoặc đổi mã mời (ADR-0002):
 * <pre>{@code
 * Challenge challenge = challengeRepository.findById(id).orElseThrow(...);
 * accessGuard.requireHost(challenge.getHostUserId());
 * }</pre>
 *
 * SYSTEM_ADMIN cũng không được sửa dữ liệu cá nhân của người khác qua API thành viên; việc quản trị
 * đi qua nhóm /api/v1/admin/** riêng.
 */
@Component
public class AccessGuard {

    /** Người dùng của request hiện tại. Không có (lỗi cấu hình bảo mật) → 401 UNAUTHORIZED. */
    public AuthenticatedUser currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user) {
            return user;
        }
        throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }

    public Long currentUserId() {
        return currentUser().userId();
    }

    public boolean isSystemAdmin() {
        return "SYSTEM_ADMIN".equals(currentUser().role());
    }

    /** Tài nguyên không thuộc người đang đăng nhập → 403 NOT_RESOURCE_OWNER. */
    public void requireOwner(Long ownerUserId) {
        if (ownerUserId == null || !ownerUserId.equals(currentUserId())) {
            throw new BusinessException(ErrorCode.NOT_RESOURCE_OWNER);
        }
    }

    /**
     * Chỉ host của thử thách được thao tác. Host là vai trò trong từng thử thách
     * (challenge_participants.role_in_challenge = HOST), không phải vai trò tài khoản (ADR-0002).
     */
    public void requireHost(Long hostUserId) {
        requireOwner(hostUserId);
    }
}
