import Link from "next/link";

interface AuthTabsProps {
  active: "login" | "register";
}

const tabs = [
  { key: "login", label: "Đăng nhập", href: "/login" },
  { key: "register", label: "Đăng ký", href: "/register" },
] as const;

/** Tab chuyển giữa Đăng nhập và Đăng ký. */
export function AuthTabs({ active }: AuthTabsProps) {
  return (
    <nav
      aria-label="Chọn đăng nhập hoặc đăng ký"
      className="grid grid-cols-2 gap-1 rounded-[12px] bg-primary-50 p-1"
    >
      {tabs.map((tab) => {
        const isActive = tab.key === active;
        return (
          <Link
            key={tab.key}
            href={tab.href}
            aria-current={isActive ? "page" : undefined}
            className={`rounded-[10px] py-2.5 text-center text-sm font-semibold transition-colors ${
              isActive
                ? "bg-white text-primary-600 shadow-sm"
                : "text-slate-600 hover:text-slate-900"
            }`}
          >
            {tab.label}
          </Link>
        );
      })}
    </nav>
  );
}
