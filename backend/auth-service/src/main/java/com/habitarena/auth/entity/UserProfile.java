package com.habitarena.auth.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

/**
 * Bảng user_profiles: tên hiển thị, múi giờ IANA (nguồn múi giờ cho cả hệ thống), cài đặt nhắc
 * và mức riêng tư.
 */
@Entity
@Table(name = "user_profiles")
public class UserProfile extends BaseEntity {

    public static final String DEFAULT_TIMEZONE = "Asia/Ho_Chi_Minh";

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "display_name", nullable = false, length = 100)
    private String displayName;

    @Column(name = "avatar_url", length = 500)
    private String avatarUrl;

    @Column(name = "timezone_iana", nullable = false, length = 64)
    private String timezoneIana = DEFAULT_TIMEZONE;

    @Column(name = "reminder_enabled", nullable = false)
    private boolean reminderEnabled = true;

    @Column(name = "reminder_hour", nullable = false, columnDefinition = "TINYINT")
    private int reminderHour = 21;

    @Enumerated(EnumType.STRING)
    @Column(name = "privacy_level", nullable = false, length = 20)
    private PrivacyLevel privacyLevel = PrivacyLevel.FRIENDS;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected UserProfile() {
    }

    public UserProfile(User user, String displayName, String timezoneIana) {
        this.user = user;
        this.displayName = displayName;
        if (timezoneIana != null) {
            this.timezoneIana = timezoneIana;
        }
    }

    /**
     * Ghi đè toàn bộ các trường người dùng được sửa (PUT /profile/me).
     * Dữ liệu đã được kiểm tra ở tầng service trước khi gọi.
     */
    public void update(String displayName, String avatarUrl, String timezoneIana,
                       boolean reminderEnabled, int reminderHour, PrivacyLevel privacyLevel) {
        this.displayName = displayName;
        this.avatarUrl = avatarUrl;
        this.timezoneIana = timezoneIana;
        this.reminderEnabled = reminderEnabled;
        this.reminderHour = reminderHour;
        this.privacyLevel = privacyLevel;
    }

    public User getUser() {
        return user;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getAvatarUrl() {
        return avatarUrl;
    }

    public String getTimezoneIana() {
        return timezoneIana;
    }

    public boolean isReminderEnabled() {
        return reminderEnabled;
    }

    public int getReminderHour() {
        return reminderHour;
    }

    public PrivacyLevel getPrivacyLevel() {
        return privacyLevel;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
