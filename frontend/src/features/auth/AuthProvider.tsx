"use client";

import { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react";
import { logout as logoutRequest } from "@/services/auth.service";
import {
  AUTH_CHANGED_EVENT,
  TOKEN_STORAGE_KEY,
  getSession,
  saveTokens,
} from "@/lib/token-storage";
import type { AuthTokens, RoleName, UserSummary } from "@/types/auth";

/**
 * - loading: chưa đọc xong phiên (lần render đầu, phía server không có localStorage)
 * - authenticated / unauthenticated: đã biết chắc
 */
export type AuthStatus = "loading" | "authenticated" | "unauthenticated";

interface AuthContextValue {
  status: AuthStatus;
  user: UserSummary | null;
  /** Lưu token sau khi đăng nhập/đăng ký. remember = false → mất khi đóng tab. */
  signIn: (tokens: AuthTokens, remember?: boolean) => void;
  /** Thu hồi refresh token phía server rồi xoá phiên phía trình duyệt. */
  signOut: () => Promise<void>;
  hasRole: (...roles: RoleName[]) => boolean;
}

const AuthContext = createContext<AuthContextValue | null>(null);

function readState(): { status: AuthStatus; user: UserSummary | null } {
  const session = getSession();
  return session
    ? { status: "authenticated", user: session.user }
    : { status: "unauthenticated", user: null };
}

/** Giữ trạng thái đăng nhập cho toàn ứng dụng, đồng bộ giữa các tab. */
export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [state, setState] = useState<{ status: AuthStatus; user: UserSummary | null }>({
    status: "loading",
    user: null,
  });

  useEffect(() => {
    const sync = () => setState(readState());
    sync();

    // Tab hiện tại: token-storage phát sự kiện khi lưu/xoá (kể cả khi API client tự làm mới token)
    window.addEventListener(AUTH_CHANGED_EVENT, sync);
    // Tab khác: trình duyệt phát "storage" khi localStorage đổi
    const onStorage = (e: StorageEvent) => {
      if (e.key === null || e.key === TOKEN_STORAGE_KEY) sync();
    };
    window.addEventListener("storage", onStorage);
    return () => {
      window.removeEventListener(AUTH_CHANGED_EVENT, sync);
      window.removeEventListener("storage", onStorage);
    };
  }, []);

  const signIn = useCallback((tokens: AuthTokens, remember = true) => {
    saveTokens(tokens, remember);
  }, []);

  const signOut = useCallback(async () => {
    await logoutRequest();
  }, []);

  const value = useMemo<AuthContextValue>(
    () => ({
      ...state,
      signIn,
      signOut,
      hasRole: (...roles) => state.user !== null && roles.includes(state.user.role),
    }),
    [state, signIn, signOut],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth phải dùng bên trong <AuthProvider>");
  return ctx;
}
