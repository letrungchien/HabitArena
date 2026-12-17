"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { createContext, useContext, useState } from "react";

/** Form đang gửi thì khoá tab và các link chuyển trang để người dùng không bấm nhầm. */
const AuthBusyContext = createContext<(busy: boolean) => void>(() => {});
export const useSetAuthBusy = () => useContext(AuthBusyContext);

const tabs = [
  {
    key: "login",
    label: "Đăng nhập",
    href: "/login",
    title: "Chào mừng trở lại 👋",
    subtitle: "Đăng nhập để giữ chuỗi ngày của bạn không bị đứt.",
  },
  {
    key: "register",
    label: "Đăng ký",
    href: "/register",
    title: "Vào đấu trường thôi! 🏁",
    subtitle: "Tạo tài khoản miễn phí, bắt đầu chuỗi đầu tiên.",
  },
] as const;

/**
 * Khung thẻ dùng chung cho /login và /register: tab trượt, tiêu đề theo trang.
 * Nằm trong layout nên khi đổi tab, thanh chọn trượt mượt thay vì nhảy.
 */
export function AuthCard({ children }: { children: React.ReactNode }) {
  const pathname = usePathname();
  const [busy, setBusy] = useState(false);
  const activeIndex = pathname.startsWith("/register") ? 1 : 0;
  const active = tabs[activeIndex];

  return (
    <AuthBusyContext.Provider value={setBusy}>
      <div className="relative rounded-[20px] border border-slate-200/80 bg-white p-6 shadow-2xl shadow-primary-900/10 motion-safe:animate-fade-up sm:p-8">
        <nav
          aria-label="Chọn đăng nhập hoặc đăng ký"
          className="relative grid grid-cols-2 rounded-[12px] bg-primary-50 p-1"
        >
          <span
            aria-hidden="true"
            className="absolute inset-y-1 left-1 w-[calc(50%-4px)] rounded-[10px] bg-white shadow-sm shadow-primary-900/10 transition-transform duration-300 ease-out"
            style={{ transform: `translateX(${activeIndex * 100}%)` }}
          />
          {tabs.map((tab, i) => {
            const isActive = i === activeIndex;
            return (
              <Link
                key={tab.key}
                href={tab.href}
                aria-current={isActive ? "page" : undefined}
                aria-disabled={busy || undefined}
                tabIndex={busy ? -1 : undefined}
                className={`relative z-10 rounded-[10px] py-2.5 text-center text-sm font-semibold transition-colors ${
                  isActive ? "text-primary-600" : "text-slate-600 hover:text-slate-900"
                } ${busy ? "pointer-events-none opacity-60" : ""}`}
              >
                {tab.label}
              </Link>
            );
          })}
        </nav>

        <div key={active.key} className="motion-safe:animate-fade-up">
          <h1 className="mt-7 text-2xl font-extrabold tracking-tight text-slate-900">{active.title}</h1>
          <p className="mt-1.5 text-balance text-[15px] text-slate-500">{active.subtitle}</p>
          <div className="mt-6">{children}</div>
        </div>
      </div>
    </AuthBusyContext.Provider>
  );
}

/** Link chuyển giữa đăng nhập/đăng ký ở cuối form, tự khoá khi đang gửi. */
export function AuthSwitchLink({ href, children, disabled }: { href: string; children: React.ReactNode; disabled?: boolean }) {
  return (
    <Link
      href={href}
      aria-disabled={disabled || undefined}
      tabIndex={disabled ? -1 : undefined}
      className={`font-semibold text-primary-600 hover:underline ${disabled ? "pointer-events-none opacity-60" : ""}`}
    >
      {children}
    </Link>
  );
}

/** Nút gửi chính: nền gradient, vệt sáng lướt qua khi rê chuột, vòng quay khi đang gửi. */
export function AuthSubmitButton({ loading, label, loadingLabel }: { loading: boolean; label: string; loadingLabel: string }) {
  return (
    <button
      type="submit"
      disabled={loading}
      className="group relative flex w-full items-center justify-center gap-2 overflow-hidden rounded-[12px] bg-gradient-to-r from-primary-600 via-[#5B45E8] to-[#7C3AED] px-4 py-3.5 text-base font-semibold text-white shadow-lg shadow-primary-600/30 transition hover:shadow-xl hover:shadow-primary-600/40 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary-600 active:scale-[0.99] disabled:cursor-wait disabled:opacity-80"
    >
      <span
        aria-hidden="true"
        className="absolute inset-y-0 left-0 w-1/3 -translate-x-[120%] bg-white/25 blur-sm motion-safe:group-hover:animate-shine"
      />
      {loading ? (
        <svg className="size-5 animate-spin" viewBox="0 0 24 24" fill="none" aria-hidden="true">
          <circle cx="12" cy="12" r="9" stroke="currentColor" strokeOpacity="0.3" strokeWidth="3" />
          <path d="M21 12a9 9 0 0 0-9-9" stroke="currentColor" strokeWidth="3" strokeLinecap="round" />
        </svg>
      ) : null}
      <span className="relative">{loading ? loadingLabel : label}</span>
      {!loading && (
        <svg
          viewBox="0 0 20 20"
          fill="currentColor"
          className="relative size-5 transition-transform group-hover:translate-x-1"
          aria-hidden="true"
        >
          <path
            fillRule="evenodd"
            d="M3 10a.75.75 0 0 1 .75-.75h10.6l-3.9-3.7a.75.75 0 1 1 1.04-1.1l5.25 5a.75.75 0 0 1 0 1.1l-5.25 5a.75.75 0 1 1-1.04-1.1l3.9-3.7H3.75A.75.75 0 0 1 3 10Z"
            clipRule="evenodd"
          />
        </svg>
      )}
    </button>
  );
}
