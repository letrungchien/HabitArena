package com.habitarena.auth.dto.request;

import com.habitarena.auth.entity.RoleName;
import jakarta.validation.constraints.NotNull;

/** Body của PATCH /admin/users/{userId}/role (openapi: ChangeRoleRequest). */
public record ChangeRoleRequest(@NotNull(message = "không được để trống") RoleName role) {
}
