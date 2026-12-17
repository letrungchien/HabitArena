"use client";

import Link from "next/link";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import { useEffect } from "react";
import { useAuth } from "@/features/auth/AuthProvider";
import { AuthLoading } from "@/features/auth/components/AuthLoading";
import { loginUrl } from "@/features/auth/lib/redirect";
import type { RoleName } from "@/types/auth";

/**
 * Bảo vệ trang cần đăng nhập. Chưa đăng nhập → chuyển về /login?redirect=<trang hiện tại>,
 * đăng nhập xong sẽ quay lại đúng trang đó.
 * roles: giới hạn theo vai trò (ví dụ ["SYSTEM_ADMIN"] cho trang quản trị); không đủ quyền → báo 403.
 *
 * Đây là lớp trải nghiệm người dùng. Bảo mật thật nằm ở backend: API luôn kiểm tra JWT và quyền.
 */
export function RequireAuth({ children, roles }: { children: React.ReactNode; roles?: RoleName[] }) {
  const { status, hasRole } = useAuth();
  const router = useRouter();
  const pathname = usePathname();
  const searchParams = useSearchParams();

  useEffect(() => {
    if (status !== "unauthenticated") return;
    const query = searchParams.toString();
    router.replace(loginUrl(query ? `${pathname}?${query}` : pathname));
  }, [status, pathname, searchParams, router]);

  if (status !== "authenticated") return <AuthLoading />;

  if (roles && !hasRole(...roles)) {
    return (
      <div className="mx-auto max-w-md py-16 text-center">
        <p className="text-5xl font-extrabold text-primary-600">403</p>
        <h2 className="mt-4 text-xl font-bold text-slate-900">Bạn không có quyền vào trang này</h2>
        <p className="mt-2 text-slate-600">Trang này chỉ dành cho quản trị viên hệ thống.</p>
        <Link
          href="/today"
          className="mt-6 inline-flex rounded-[12px] bg-primary-600 px-5 py-3 font-semibold text-white hover:bg-primary-700"
        >
          Về trang Hôm nay
        </Link>
      </div>
    );
  }

  return <>{children}</>;
}
