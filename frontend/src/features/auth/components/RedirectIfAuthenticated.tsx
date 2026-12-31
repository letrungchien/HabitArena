"use client";

import { useRouter, useSearchParams } from "next/navigation";
import { useEffect } from "react";
import { useAuth } from "@/features/auth/AuthProvider";
import { AuthLoading } from "@/features/auth/components/AuthLoading";
import { safeRedirect } from "@/features/auth/lib/redirect";

/**
 * Dùng cho /login và /register: đã đăng nhập thì không cần ở lại đây,
 * chuyển thẳng vào ứng dụng (hoặc trang trong ?redirect=).
 */
export function RedirectIfAuthenticated({ children }: { children: React.ReactNode }) {
  const { status } = useAuth();
  const router = useRouter();
  const searchParams = useSearchParams();

  useEffect(() => {
    if (status === "authenticated") router.replace(safeRedirect(searchParams.get("redirect")));
  }, [status, searchParams, router]);

  if (status === "authenticated") return <AuthLoading />;
  return <>{children}</>;
}
