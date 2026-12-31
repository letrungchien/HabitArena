package com.habitarena.auth.dto.response;

import com.habitarena.auth.entity.PrivacyLevel;
import com.habitarena.auth.entity.UserProfile;

import java.time.Instant;

/** Hồ sơ của người đang đăng nhập (openapi: Profile). */
public record ProfileResponse(
        Long userId,
        String email,
        String role,
        String displayName,
        String avatarUrl,
        String timezoneIana,
        boolean reminderEnabled,
        int reminderHour,
        PrivacyLevel privacyLevel,
        Instant updatedAt
) {

    public static ProfileResponse from(UserProfile profile) {
        var user = profile.getUser();
        return new ProfileResponse(user.getId(), user.getEmail(), user.getRole().getName().name(),
                profile.getDisplayName(), profile.getAvatarUrl(), profile.getTimezoneIana(),
                profile.isReminderEnabled(), profile.getReminderHour(), profile.getPrivacyLevel(),
                profile.getUpdatedAt());
    }
}
