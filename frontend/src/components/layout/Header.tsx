"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { LogoMark } from "@/components/brand/Logo";
import { NavIcon } from "@/components/icons/NavIcon";
import { getPageTitle } from "@/constants/navigation";
import { ConnectionBadge } from "@/components/layout/ConnectionBadge";
import { UserMenu } from "@/components/layout/UserMenu";
import { UnreadBadge } from "@/features/notifications/components/UnreadBadge";
import { useNotifications } from "@/features/notifications/NotificationProvider";

/**
 * Header trên cùng: tiêu đề trang, chuông thông báo, menu tài khoản (tên, email, đăng xuất).
 */
export function Header() {
  const pathname = usePathname();
  const title = getPageTitle(pathname);
  const { unreadCount } = useNotifications();

  return (
    <header className="sticky top-0 z-20 border-b border-slate-200 bg-surface/90 backdrop-blur">
      <div className="flex h-16 items-center justify-between gap-4 px-4 sm:px-6 lg:px-8">
        <div className="flex items-center gap-3">
          <Link href="/today" className="md:hidden" aria-label="Về trang Hôm nay">
            <LogoMark tone="dark" />
          </Link>
          <h1 className="text-lg font-bold text-slate-900 sm:text-xl">{title}</h1>
        </div>

        <div className="flex items-center gap-2 sm:gap-3">
          <ConnectionBadge />
          <Link
            href="/notifications"
            aria-label={unreadCount > 0 ? `Thông báo, ${unreadCount} chưa đọc` : "Thông báo"}
            className="relative inline-flex size-10 items-center justify-center rounded-full text-slate-600 hover:bg-white hover:text-slate-900"
          >
            <NavIcon name="notifications" className="size-6" />
            <UnreadBadge count={unreadCount} className="absolute -top-0.5 left-5 ring-2 ring-surface" />
          </Link>
          <UserMenu />
        </div>
      </div>
    </header>
  );
}
