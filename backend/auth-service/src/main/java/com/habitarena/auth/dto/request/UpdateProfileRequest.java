package com.habitarena.auth.dto.request;

import com.habitarena.auth.entity.PrivacyLevel;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Body PUT /api/v1/profile/me (openapi: UpdateProfileRequest). Ghi đè toàn bộ các trường sửa được,
 * nên mọi trường trừ avatarUrl đều bắt buộc. Không có userId: hồ sơ được sửa luôn là của người
 * đang đăng nhập (lấy từ JWT), client không chọn được hồ sơ người khác.
 */
public record UpdateProfileRequest(
        @NotBlank(message = "Vui lòng nhập tên hiển thị.")
        @Size(min = 2, max = 100, message = "Tên hiển thị phải từ 2 đến 100 ký tự.")
        String displayName,

        /* Bỏ trống hoặc null = không dùng ảnh đại diện */
        @Size(max = 500, message = "Đường dẫn ảnh đại diện tối đa 500 ký tự.")
        @Pattern(regexp = "^$|^(?i)https?://[^\\s/?#]+[^\\s]*$",
                message = "Ảnh đại diện phải là đường dẫn bắt đầu bằng http:// hoặc https://.")
        String avatarUrl,

        @NotBlank(message = "Vui lòng chọn múi giờ.")
        @Size(max = 64, message = "Múi giờ không hợp lệ.")
        String timezoneIana,

        @NotNull(message = "Vui lòng chọn bật hoặc tắt nhắc nhở.")
        Boolean reminderEnabled,

        @NotNull(message = "Vui lòng chọn giờ nhắc.")
        @Min(value = 0, message = "Giờ nhắc phải từ 0 đến 23.")
        @Max(value = 23, message = "Giờ nhắc phải từ 0 đến 23.")
        Integer reminderHour,

        @NotNull(message = "Vui lòng chọn mức riêng tư.")
        PrivacyLevel privacyLevel
) {
}
