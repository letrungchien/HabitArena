package com.habitarena.challenge.dto.request;

import jakarta.validation.constraints.NotNull;

/** Body PATCH /challenges/{id}/participants/me (openapi: UpdateParticipationRequest). */
public record UpdateParticipationRequest(
        @NotNull(message = "Vui lòng chọn thói quen gắn với thử thách.")
        Long linkedHabitId
) {
}
