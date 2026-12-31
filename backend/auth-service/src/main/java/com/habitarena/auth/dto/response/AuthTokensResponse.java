package com.habitarena.auth.dto.response;

/**
 * Cặp token trả về sau đăng ký / đăng nhập / refresh (openapi: AuthTokens).
 *
 * @param expiresIn        số giây access token còn hiệu lực
 * @param refreshExpiresIn số giây refresh token còn hiệu lực
 */
public record AuthTokensResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn,
        long refreshExpiresIn,
        UserSummary user
) {
    public static final String BEARER = "Bearer";
}
