"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { LogoMark } from "@/components/brand/Logo";
import { NavIcon } from "@/components/icons/NavIcon";
import { NAV_ITEMS, isNavActive } from "@/constants/navigation";
import { UnreadBadge } from "@/features/notifications/components/UnreadBadge";
import { useNotifications } from "@/features/notifications/NotificationProvider";

/** Sidebar trái cố định, chỉ hiện từ màn hình ≥ 768px (md). */
export function Sidebar() {
  const pathname = usePathname();
  const { unreadCount } = useNotifications();

  return (
    <aside className="fixed inset-y-0 left-0 z-30 hidden w-64 flex-col border-r border-slate-200 bg-white md:flex lg:w-72">
      <Link href="/today" className="flex items-center gap-3 px-6 pt-6 pb-8">
        <LogoMark tone="dark" />
        <span>
          <span className="block text-xl font-extrabold tracking-tight text-primary-700">
            HabitArena
          </span>
          <span className="block text-xs text-slate-500">Gamified Habit Tracker</span>
        </span>
      </Link>

      <nav aria-label="Menu chính" className="flex-1 overflow-y-auto px-4">
        <ul className="space-y-1">
          {NAV_ITEMS.map((item) => {
            const active = isNavActive(pathname, item.href);
            return (
              <li key={item.href}>
                <Link
                  href={item.href}
                  aria-current={active ? "page" : undefined}
                  className={`flex items-center gap-3 rounded-[12px] px-4 py-3 text-[15px] transition-colors ${
                    active
                      ? "bg-primary-50 font-semibold text-primary-700"
                      : "text-slate-700 hover:bg-slate-50 hover:text-slate-900"
                  }`}
                >
                  <NavIcon name={item.icon} className="size-5" />
                  {item.label}
                  {item.href === "/notifications" && <UnreadBadge count={unreadCount} className="ml-auto" />}
                </Link>
              </li>
            );
          })}
        </ul>
      </nav>
    </aside>
  );
}
