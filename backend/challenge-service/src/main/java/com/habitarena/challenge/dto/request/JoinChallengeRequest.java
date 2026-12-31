package com.habitarena.challenge.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Body POST /challenges/join (openapi: JoinChallengeRequest). */
public record JoinChallengeRequest(
        @NotBlank(message = "Vui lòng nhập mã mời.")
        @Size(max = 32, message = "Mã mời tối đa 32 ký tự.")
        String inviteCode,

        @NotNull(message = "Vui lòng chọn thói quen gắn với thử thách.")
        Long linkedHabitId
) {
}
