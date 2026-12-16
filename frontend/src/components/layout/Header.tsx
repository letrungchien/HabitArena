"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { LogoMark } from "@/components/brand/Logo";
import { NavIcon } from "@/components/icons/NavIcon";
import { getPageTitle } from "@/constants/navigation";

/**
 * Header trên cùng: tiêu đề trang, chuông thông báo, avatar.
 * Số thông báo chưa đọc và thông tin người dùng sẽ nối API ở các task sau.
 */
export function Header() {
  const pathname = usePathname();
  const title = getPageTitle(pathname);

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
          <Link
            href="/notifications"
            aria-label="Thông báo"
            className="inline-flex size-10 items-center justify-center rounded-full text-slate-600 hover:bg-white hover:text-slate-900"
          >
            <NavIcon name="notifications" className="size-6" />
          </Link>
          <Link
            href="/profile"
            aria-label="Hồ sơ"
            className="inline-flex size-10 items-center justify-center rounded-full bg-primary-100 text-primary-700 hover:bg-primary-200"
          >
            <NavIcon name="profile" className="size-5" />
          </Link>
        </div>
      </div>
    </header>
  );
}
