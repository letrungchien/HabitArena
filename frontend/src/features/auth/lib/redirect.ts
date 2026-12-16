/** Trang mặc định sau khi đăng nhập. */
export const DEFAULT_AFTER_LOGIN = "/today";

/**
 * Chỉ chấp nhận đường dẫn nội bộ ("/habits?x=1"), chặn chuyển hướng ra trang ngoài
 * kiểu "?redirect=https://trang-gia-mao.com" hoặc "//trang-gia-mao.com" (open redirect).
 */
export function safeRedirect(target: string | null | undefined): string {
  if (!target) return DEFAULT_AFTER_LOGIN;
  if (!target.startsWith("/") || target.startsWith("//") || target.startsWith("/\\")) {
    return DEFAULT_AFTER_LOGIN;
  }
  if (target.startsWith("/login") || target.startsWith("/register")) return DEFAULT_AFTER_LOGIN;
  return target;
}

/** Đường dẫn trang đăng nhập, nhớ trang người dùng đang muốn vào để quay lại sau khi đăng nhập. */
export function loginUrl(currentPath: string, reason?: "session_expired"): string {
  const params = new URLSearchParams();
  if (currentPath && currentPath !== "/" && currentPath !== DEFAULT_AFTER_LOGIN) {
    params.set("redirect", currentPath);
  }
  if (reason) params.set("reason", reason);
  const query = params.toString();
  return query ? `/login?${query}` : "/login";
}
