package com.habitarena.auth.repository;

import com.habitarena.auth.entity.RefreshToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    /**
     * Khoá dòng (SELECT ... FOR UPDATE) khi đổi token: hai request refresh cùng lúc với một token
     * thì chỉ một request thành công, request còn lại thấy token đã bị thu hồi.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {"user", "user.role"})
    Optional<RefreshToken> findByTokenHash(String tokenHash);
}
