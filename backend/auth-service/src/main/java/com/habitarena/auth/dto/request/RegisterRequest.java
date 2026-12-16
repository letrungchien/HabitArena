package com.habitarena.auth.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Body POST /api/v1/auth/register (openapi: RegisterRequest). */
public record RegisterRequest(
        @NotBlank(message = "Vui lòng nhập email.")
        @Email(message = "Email không đúng định dạng.")
        @Size(max = 150, message = "Email tối đa 150 ký tự.")
        String email,

        @NotBlank(message = "Vui lòng nhập mật khẩu.")
        @Size(min = 8, max = 72, message = "Mật khẩu phải từ 8 đến 72 ký tự.")
        @Pattern(regexp = "^(?=.*\\p{L})(?=.*\\d).+$", message = "Mật khẩu cần có ít nhất một chữ cái và một chữ số.")
        String password,

        @NotBlank(message = "Vui lòng nhập tên hiển thị.")
        @Size(min = 2, max = 100, message = "Tên hiển thị phải từ 2 đến 100 ký tự.")
        String displayName,

        /* Múi giờ IANA, bỏ trống dùng Asia/Ho_Chi_Minh */
        @Size(max = 64, message = "Múi giờ không hợp lệ.")
        String timezoneIana
) {
}
