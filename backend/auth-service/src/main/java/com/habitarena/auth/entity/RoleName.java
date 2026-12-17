package com.habitarena.auth.entity;

/**
 * Hai vai trò tài khoản của hệ thống (bảng roles, openapi RoleName).
 * Quyền "chủ thử thách" không phải vai trò tài khoản mà là vai trò trong từng thử thách
 * (challenge_participants.role_in_challenge = HOST), do challenge-service kiểm tra.
 */
public enum RoleName {
    MEMBER,
    SYSTEM_ADMIN
}
