import type { AuthTokens } from "@/types/auth";

/**
 * Lưu phiên đăng nhập phía trình duyệt.
 * - "Ghi nhớ đăng nhập" → localStorage (giữ sau khi đóng trình duyệt)
 * - Không ghi nhớ → sessionStorage (mất khi đóng tab)
 * Khi làm mới token, giữ nguyên nơi lưu cũ để không đổi lựa chọn của người dùng.
 *
 * Mỗi lần lưu/xoá đều phát sự kiện AUTH_CHANGED_EVENT để AuthProvider cập nhật ngay trong tab hiện tại;
 * các tab khác nhận sự kiện "storage" của trình duyệt (đăng xuất ở một tab thì tab kia cũng thoát).
 */
export const TOKEN_STORAGE_KEY = "habitarena.auth";
export const AUTH_CHANGED_EVENT = "habitarena:auth-changed";

/** Token kèm thời điểm refresh token hết hạn (ms), tính lúc lưu từ refreshExpiresIn. */
export interface StoredSession extends AuthTokens {
  refreshExpiresAt: number;
}

function isBrowser(): boolean {
  return typeof window !== "undefined";
}

function readFrom(storage: Storage): StoredSession | null {
  const raw = storage.getItem(TOKEN_STORAGE_KEY);
  if (!raw) return null;
  try {
    const parsed = JSON.parse(raw) as Partial<StoredSession>;
    if (!parsed.accessToken || !parsed.refreshToken || !parsed.user) {
      storage.removeItem(TOKEN_STORAGE_KEY);
      return null;
    }
    return parsed as StoredSession;
  } catch {
    storage.removeItem(TOKEN_STORAGE_KEY);
    return null;
  }
}

function notifyChanged(): void {
  window.dispatchEvent(new Event(AUTH_CHANGED_EVENT));
}

/**
 * Phiên đang lưu, hoặc null nếu chưa đăng nhập.
 * Refresh token đã quá hạn thì coi như đã đăng xuất (không thể làm mới nữa) và xoá luôn.
 */
export function getSession(): StoredSession | null {
  if (!isBrowser()) return null;
  const session = readFrom(window.localStorage) ?? readFrom(window.sessionStorage);
  if (session?.refreshExpiresAt && session.refreshExpiresAt <= Date.now()) {
    window.localStorage.removeItem(TOKEN_STORAGE_KEY);
    window.sessionStorage.removeItem(TOKEN_STORAGE_KEY);
    return null;
  }
  return session;
}

export function getTokens(): AuthTokens | null {
  return getSession();
}

export function getAccessToken(): string | null {
  return getSession()?.accessToken ?? null;
}

export function getRefreshToken(): string | null {
  return getSession()?.refreshToken ?? null;
}

/** true nếu token hiện tại đang nằm trong localStorage (người dùng chọn ghi nhớ). */
export function isRemembered(): boolean {
  if (!isBrowser()) return false;
  return window.localStorage.getItem(TOKEN_STORAGE_KEY) !== null;
}

export function saveTokens(tokens: AuthTokens, remember = true): void {
  if (!isBrowser()) return;
  const session: StoredSession = {
    ...tokens,
    refreshExpiresAt: Date.now() + tokens.refreshExpiresIn * 1000,
  };
  const value = JSON.stringify(session);
  if (remember) {
    window.sessionStorage.removeItem(TOKEN_STORAGE_KEY);
    window.localStorage.setItem(TOKEN_STORAGE_KEY, value);
  } else {
    window.localStorage.removeItem(TOKEN_STORAGE_KEY);
    window.sessionStorage.setItem(TOKEN_STORAGE_KEY, value);
  }
  notifyChanged();
}

/**
 * Cập nhật thông tin người dùng đang lưu (ví dụ sau khi đổi tên hiển thị ở trang Hồ sơ)
 * để header và menu tài khoản hiện ngay tên mới, không cần đăng nhập lại.
 */
export function updateStoredUser(changes: Partial<AuthTokens["user"]>): void {
  if (!isBrowser()) return;
  for (const storage of [window.localStorage, window.sessionStorage]) {
    const session = readFrom(storage);
    if (!session) continue;
    storage.setItem(
      TOKEN_STORAGE_KEY,
      JSON.stringify({ ...session, user: { ...session.user, ...changes } }),
    );
  }
  notifyChanged();
}

export function clearTokens(): void {
  if (!isBrowser()) return;
  window.localStorage.removeItem(TOKEN_STORAGE_KEY);
  window.sessionStorage.removeItem(TOKEN_STORAGE_KEY);
  notifyChanged();
}

/**
 * Đánh dấu "phiên vừa hết hạn" để trang đăng nhập giải thích vì sao người dùng bị đưa về đây,
 * kể cả khi việc chuyển trang do bộ bảo vệ route thực hiện (không mang theo ?reason=).
 */
const SESSION_EXPIRED_FLAG = "habitarena.sessionExpired";

export function markSessionExpired(): void {
  if (!isBrowser()) return;
  window.sessionStorage.setItem(SESSION_EXPIRED_FLAG, "1");
}

/** Đọc rồi xoá cờ hết phiên (chỉ báo một lần). */
export function consumeSessionExpired(): boolean {
  if (!isBrowser()) return false;
  const expired = window.sessionStorage.getItem(SESSION_EXPIRED_FLAG) !== null;
  window.sessionStorage.removeItem(SESSION_EXPIRED_FLAG);
  return expired;
}
