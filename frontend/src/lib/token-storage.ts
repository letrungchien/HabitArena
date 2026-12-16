import type { AuthTokens } from "@/types/auth";

/**
 * Lưu cặp token phía trình duyệt.
 * - "Ghi nhớ đăng nhập" → localStorage (giữ sau khi đóng trình duyệt)
 * - Không ghi nhớ → sessionStorage (mất khi đóng tab)
 * Khi làm mới token, giữ nguyên nơi lưu cũ để không đổi lựa chọn của người dùng.
 */
const TOKEN_STORAGE_KEY = "habitarena.auth";

function isBrowser(): boolean {
  return typeof window !== "undefined";
}

function readFrom(storage: Storage): AuthTokens | null {
  const raw = storage.getItem(TOKEN_STORAGE_KEY);
  if (!raw) return null;
  try {
    return JSON.parse(raw) as AuthTokens;
  } catch {
    storage.removeItem(TOKEN_STORAGE_KEY);
    return null;
  }
}

export function getTokens(): AuthTokens | null {
  if (!isBrowser()) return null;
  return readFrom(window.localStorage) ?? readFrom(window.sessionStorage);
}

export function getAccessToken(): string | null {
  return getTokens()?.accessToken ?? null;
}

export function getRefreshToken(): string | null {
  return getTokens()?.refreshToken ?? null;
}

/** true nếu token hiện tại đang nằm trong localStorage (người dùng chọn ghi nhớ). */
export function isRemembered(): boolean {
  if (!isBrowser()) return false;
  return window.localStorage.getItem(TOKEN_STORAGE_KEY) !== null;
}

export function saveTokens(tokens: AuthTokens, remember = true): void {
  if (!isBrowser()) return;
  const value = JSON.stringify(tokens);
  if (remember) {
    window.sessionStorage.removeItem(TOKEN_STORAGE_KEY);
    window.localStorage.setItem(TOKEN_STORAGE_KEY, value);
  } else {
    window.localStorage.removeItem(TOKEN_STORAGE_KEY);
    window.sessionStorage.setItem(TOKEN_STORAGE_KEY, value);
  }
}

export function clearTokens(): void {
  if (!isBrowser()) return;
  window.localStorage.removeItem(TOKEN_STORAGE_KEY);
  window.sessionStorage.removeItem(TOKEN_STORAGE_KEY);
}
