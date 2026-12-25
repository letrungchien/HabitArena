import Link from "next/link";
import { Logo } from "@/components/brand/Logo";

/** Layout đơn giản cho các trang pháp lý (Điều khoản, Chính sách bảo mật). Ai cũng xem được. */
export default function LegalLayout({ children }: { children: React.ReactNode }) {
  return (
    <div className="min-h-dvh">
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-3xl items-center justify-between px-4 py-4 sm:px-6">
          <Link href="/" aria-label="Về trang chủ HabitArena">
            <Logo tone="dark" />
          </Link>
        </div>
      </header>
      <main className="mx-auto max-w-3xl px-4 py-10 sm:px-6">
        <article className="space-y-4 rounded-[16px] border border-slate-200 bg-white p-6 text-[15px] leading-relaxed text-slate-700 sm:p-10 [&_h1]:text-3xl [&_h1]:font-extrabold [&_h1]:text-slate-900 [&_h2]:mt-8 [&_h2]:text-lg [&_h2]:font-bold [&_h2]:text-slate-900 [&_ul]:list-disc [&_ul]:space-y-1 [&_ul]:pl-6">
          {children}
        </article>
      </main>
    </div>
  );
}
