import { Suspense } from "react";
import { Logo } from "@/components/brand/Logo";
import { AuthHero } from "@/features/auth/components/AuthHero";
import { RedirectIfAuthenticated } from "@/features/auth/components/RedirectIfAuthenticated";

/**
 * Layout cho /login và /register: không có sidebar, panel giới thiệu bên trái trên desktop.
 * Đã đăng nhập thì chuyển thẳng vào ứng dụng.
 */
export default function AuthLayout({ children }: { children: React.ReactNode }) {
  return (
    <div className="flex min-h-dvh">
      <AuthHero />
      <main className="flex w-full flex-col items-center justify-center px-4 py-10 sm:px-6 lg:w-1/2 lg:px-12">
        <div className="mb-8 lg:hidden">
          <Logo tone="dark" />
        </div>
        <div className="w-full max-w-[460px]">
          <Suspense>
            <RedirectIfAuthenticated>{children}</RedirectIfAuthenticated>
          </Suspense>
        </div>
      </main>
    </div>
  );
}
