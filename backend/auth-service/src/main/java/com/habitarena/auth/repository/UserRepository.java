package com.habitarena.auth.repository;

import com.habitarena.auth.entity.RoleName;
import com.habitarena.auth.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    /** Email đã chuẩn hoá chữ thường trước khi gọi. Lấy kèm role để tạo JWT. */
    @EntityGraph(attributePaths = "role")
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    @EntityGraph(attributePaths = "role")
    Optional<User> findWithRoleById(Long id);

    /**
     * Tìm người dùng cho màn hình quản trị. emailPart (đã chuyển chữ thường) và role có thể null = không lọc.
     * Email luôn lưu chữ thường nên so sánh LIKE trực tiếp.
     */
    @Query(value = """
            SELECT u FROM User u JOIN FETCH u.role r
            WHERE (:emailPart IS NULL OR u.email LIKE CONCAT('%', :emailPart, '%'))
              AND (:role IS NULL OR r.name = :role)
            """,
            countQuery = """
            SELECT COUNT(u) FROM User u JOIN u.role r
            WHERE (:emailPart IS NULL OR u.email LIKE CONCAT('%', :emailPart, '%'))
              AND (:role IS NULL OR r.name = :role)
            """)
    Page<User> search(@Param("emailPart") String emailPart, @Param("role") RoleName role, Pageable pageable);
}
