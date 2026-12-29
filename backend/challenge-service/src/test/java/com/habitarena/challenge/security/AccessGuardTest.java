package com.habitarena.challenge.security;

import com.habitarena.challenge.exception.BusinessException;
import com.habitarena.challenge.exception.ErrorCode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** T019: kiểm tra quyền sở hữu tài nguyên dựa trên userId trong JWT. */
class AccessGuardTest {

    private final AccessGuard guard = new AccessGuard();

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void ownerPasses() {
        signIn(101L, "MEMBER");
        assertThatCode(() -> guard.requireOwner(101L)).doesNotThrowAnyException();
        assertThat(guard.currentUserId()).isEqualTo(101L);
    }

    @Test
    void otherUserGetsNotResourceOwner() {
        signIn(101L, "MEMBER");
        assertThatThrownBy(() -> guard.requireOwner(202L))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.NOT_RESOURCE_OWNER));
    }

    @Test
    void systemAdminIsNotOwnerOfOtherPeoplesData() {
        signIn(1L, "SYSTEM_ADMIN");
        assertThat(guard.isSystemAdmin()).isTrue();
        assertThatThrownBy(() -> guard.requireOwner(202L)).isInstanceOf(BusinessException.class);
    }

    @Test
    void missingOwnerIsRejected() {
        signIn(101L, "MEMBER");
        assertThatThrownBy(() -> guard.requireOwner(null)).isInstanceOf(BusinessException.class);
    }

    @Test
    void noAuthenticatedUserGivesUnauthorized() {
        assertThatThrownBy(guard::currentUser)
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED));
    }

    @Test
    void onlyHostOfThisChallengeCanManageIt() {
        signIn(101L, "MEMBER");
        assertThatCode(() -> guard.requireHost(101L)).doesNotThrowAnyException();
        assertThatThrownBy(() -> guard.requireHost(202L))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.NOT_RESOURCE_OWNER));
    }

    private static void signIn(Long userId, String role) {
        var user = new AuthenticatedUser(userId, "user" + userId + "@habitarena.vn", role,
                ZoneId.of("Asia/Ho_Chi_Minh"));
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                user, null, List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }
}
