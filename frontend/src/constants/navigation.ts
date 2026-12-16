import type { IconName } from "@/components/icons/NavIcon";

/**
 * Danh sách menu dùng chung cho Sidebar (desktop) và BottomNav (mobile).
 * Thêm/bớt màn hình chỉ cần sửa ở đây.
 */
export interface NavItem {
  href: string;
  label: string;
  icon: IconName;
  /** Hiện trên thanh menu đáy khi ở mobile (tối đa 5 mục, theo T003 mục 7) */
  mobile: boolean;
}

export const NAV_ITEMS: NavItem[] = [
  { href: "/today", label: "Hôm nay", icon: "today", mobile: true },
  { href: "/habits", label: "Thói quen", icon: "habits", mobile: true },
  { href: "/challenges", label: "Thử thách", icon: "challenges", mobile: true },
  { href: "/leaderboard", label: "Bảng xếp hạng", icon: "leaderboard", mobile: false },
  { href: "/coach", label: "AI Coach", icon: "coach", mobile: true },
  { href: "/notifications", label: "Thông báo", icon: "notifications", mobile: false },
  { href: "/profile", label: "Hồ sơ", icon: "profile", mobile: true },
];

export const MOBILE_NAV_ITEMS = NAV_ITEMS.filter((item) => item.mobile);

/** true nếu pathname thuộc mục menu (kể cả trang con, ví dụ /habits/new thuộc /habits). */
export function isNavActive(pathname: string, href: string): boolean {
  return pathname === href || pathname.startsWith(`${href}/`);
}

/** Tiêu đề hiển thị trên header theo đường dẫn hiện tại. */
export function getPageTitle(pathname: string): string {
  if (pathname === "/habits/new") return "Tạo thói quen";
  if (/^\/habits\/[^/]+\/session$/.test(pathname)) return "Phiên tập trung";
  return NAV_ITEMS.find((item) => isNavActive(pathname, item.href))?.label ?? "HabitArena";
}
