import { Suspense } from "react";
import { AuthCard } from "@/features/auth/components/AuthCard";
import { AuthHero, AuthMobileHero } from "@/features/auth/components/AuthHero";
import { RedirectIfAuthenticated } from "@/features/auth/components/RedirectIfAuthenticated";

/**
 * Layout cho /login và /register: không có sidebar.
 * Desktop: panel giới thiệu động bên trái. Mobile: dải giới thiệu gọn phía trên, thẻ form đè lên.
 * Thẻ form neo theo mép trên (không căn giữa) để không nhảy khi xuất hiện thông báo lỗi.
 * Đã đăng nhập thì chuyển thẳng vào ứng dụng.
 */
export default function AuthLayout({ children }: { children: React.ReactNode }) {
  return (
    <div className="flex min-h-dvh flex-col lg:flex-row">
      <AuthHero />
      <AuthMobileHero />
      <main className="relative flex w-full flex-1 flex-col items-center px-4 pb-10 sm:px-6 lg:w-1/2 lg:px-12 lg:pb-12 lg:pt-[max(3rem,10vh)]">
        {/* Nền sáng có vệt màu nhẹ cho đồng bộ với panel bên trái */}
        <div
          aria-hidden="true"
          className="pointer-events-none absolute inset-0 hidden overflow-hidden lg:block"
        >
          <div className="absolute -right-32 -top-32 size-96 rounded-full bg-primary-200/40 blur-3xl" />
          <div className="absolute -bottom-40 left-10 size-96 rounded-full bg-orange-100/60 blur-3xl" />
        </div>
        <div className="relative -mt-12 w-full max-w-[460px] lg:mt-0">
          <Suspense>
            <RedirectIfAuthenticated>
              <AuthCard>{children}</AuthCard>
            </RedirectIfAuthenticated>
          </Suspense>
        </div>
      </main>
    </div>
  );
}
