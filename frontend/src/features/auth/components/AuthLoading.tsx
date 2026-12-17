import { LogoMark } from "@/components/brand/Logo";

/** Màn hình chờ ngắn trong lúc kiểm tra phiên đăng nhập, tránh nháy nội dung trang được bảo vệ. */
export function AuthLoading() {
  return (
    <div role="status" aria-live="polite" className="flex min-h-dvh flex-col items-center justify-center gap-4">
      <LogoMark tone="dark" />
      <svg className="size-6 animate-spin text-primary-600" viewBox="0 0 24 24" fill="none" aria-hidden="true">
        <circle cx="12" cy="12" r="9" stroke="currentColor" strokeOpacity="0.25" strokeWidth="3" />
        <path d="M21 12a9 9 0 0 0-9-9" stroke="currentColor" strokeWidth="3" strokeLinecap="round" />
      </svg>
      <span className="sr-only">Đang kiểm tra đăng nhập...</span>
    </div>
  );
}
