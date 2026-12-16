import { api, toApiError } from "@/lib/api";
import type { SuccessEnvelope } from "@/types/api";
import type { AuthTokens, LoginRequest, RegisterRequest } from "@/types/auth";

const TOKEN_STORAGE_KEY = "habitarena.auth";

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
 * Lưu tạm token phía trình duyệt. `remember = true` lưu vào localStorage (giữ sau khi
 * đóng trình duyệt), `false` lưu vào sessionStorage (mất khi đóng tab).
 * Sẽ thay bằng cơ chế lưu/refresh token chính thức khi có auth-service thật.
 */
export function saveTokens(tokens: AuthTokens, remember = true): void {
  if (typeof window === "undefined") return;
  const value = JSON.stringify(tokens);
  if (remember) {
    window.sessionStorage.removeItem(TOKEN_STORAGE_KEY);
    window.localStorage.setItem(TOKEN_STORAGE_KEY, value);
  } else {
    window.localStorage.removeItem(TOKEN_STORAGE_KEY);
    window.sessionStorage.setItem(TOKEN_STORAGE_KEY, value);
  }
}
