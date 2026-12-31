"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { NavIcon } from "@/components/icons/NavIcon";
import { MOBILE_NAV_ITEMS, isNavActive } from "@/constants/navigation";

/** Thanh menu đáy 5 mục, chỉ hiện trên mobile (< 768px). */
export function BottomNav() {
  const pathname = usePathname();

  return (
    <nav
      aria-label="Menu chính"
      className="fixed inset-x-0 bottom-0 z-30 border-t border-slate-200 bg-white/95 pb-[env(safe-area-inset-bottom)] backdrop-blur md:hidden"
    >
      <ul className="grid grid-cols-5">
        {MOBILE_NAV_ITEMS.map((item) => {
          const active = isNavActive(pathname, item.href);
          return (
            <li key={item.href}>
              <Link
                href={item.href}
                aria-current={active ? "page" : undefined}
                className={`flex flex-col items-center gap-1 py-2.5 text-[11px] ${
                  active ? "font-semibold text-primary-600" : "text-slate-500"
                }`}
              >
                <NavIcon name={item.icon} className="size-6" />
                {item.label}
              </Link>
            </li>
          );
        })}
      </ul>
    </nav>
  );
}
