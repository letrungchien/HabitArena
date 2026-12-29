package com.habitarena.auth.repository;

import com.habitarena.auth.dto.response.PublicUser;
import com.habitarena.auth.dto.response.ReminderCandidate;
import com.habitarena.auth.entity.UserProfile;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserProfileRepository extends JpaRepository<UserProfile, Long> {

    Optional<UserProfile> findByUserId(Long userId);

    /** Lấy kèm user và role để trả email, vai trò trong một truy vấn (GET/PUT /profile/me). */
    @EntityGraph(attributePaths = {"user", "user.role"})
    Optional<UserProfile> findWithUserByUserId(Long userId);

    List<UserProfile> findByUserIdIn(Collection<Long> userIds);

    /** Tên hiển thị và avatar, không kèm email hay cài đặt riêng của người dùng. */
    @Query("""
            SELECT new com.habitarena.auth.dto.response.PublicUser(p.user.id, p.displayName, p.avatarUrl)
            FROM UserProfile p WHERE p.user.id IN :userIds
            """)
    List<PublicUser> findSummaries(@Param("userIds") Collection<Long> userIds);

    /** Các múi giờ đang có người bật nhắc. */
    @Query("SELECT DISTINCT p.timezoneIana FROM UserProfile p WHERE p.reminderEnabled = TRUE")
    List<String> findTimezonesWithReminder();

    /** Người dùng còn hoạt động, bật nhắc vào giờ này và ở một trong các múi giờ đã cho. */
    @Query("""
            SELECT new com.habitarena.auth.dto.response.ReminderCandidate(p.user.id, p.timezoneIana)
            FROM UserProfile p
            WHERE p.reminderEnabled = TRUE AND p.user.active = TRUE
              AND p.timezoneIana IN :timezones AND p.reminderHour = :hour
            """)
    List<ReminderCandidate> findReminderCandidates(@Param("timezones") Collection<String> timezones,
                                                   @Param("hour") int hour);
}
