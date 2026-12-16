import { api, toApiError } from "@/lib/api";
import { clearTokens, getRefreshToken, saveTokens } from "@/lib/token-storage";
import type { SuccessEnvelope } from "@/types/api";
import type { AuthTokens, LoginRequest, RegisterRequest } from "@/types/auth";

/** POST /auth/register — đăng ký và nhận luôn cặp token (201). */
export async function register(payload: RegisterRequest): Promise<AuthTokens> {
  try {
    const res = await api.post<SuccessEnvelope<AuthTokens>>(
      "/auth/register",
      payload,
    );
    return res.data.data;
  } catch (err) {
    throw toApiError(err);
  }
}

/**
 * POST /auth/login — đăng nhập bằng email và mật khẩu (200).
 * Lỗi thường gặp: 401 INVALID_CREDENTIALS, 403 ACCOUNT_DISABLED.
 */
export async function login(payload: LoginRequest): Promise<AuthTokens> {
  try {
    const res = await api.post<SuccessEnvelope<AuthTokens>>("/auth/login", payload);
    return res.data.data;
  } catch (err) {
    throw toApiError(err);
  }
}

/**
 * POST /auth/logout — thu hồi refresh token phía server rồi xoá token phía trình duyệt.
 * Dù server lỗi vẫn xoá token cục bộ để người dùng chắc chắn đăng xuất.
 */
export async function logout(): Promise<void> {
  const refreshToken = getRefreshToken();
  try {
    if (refreshToken) await api.post("/auth/logout", { refreshToken });
  } catch {
    // bỏ qua: phía client vẫn đăng xuất
  } finally {
    clearTokens();
  }
}

export { saveTokens };
