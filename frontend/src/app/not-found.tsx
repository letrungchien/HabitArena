import Link from "next/link";
import { LogoMark } from "@/components/brand/Logo";

/** Trang 404 dùng chung cho cả ứng dụng. */
export default function NotFound() {
  return (
    <main className="flex min-h-dvh flex-col items-center justify-center px-6 text-center">
      <LogoMark tone="dark" />
      <p className="mt-6 text-6xl font-extrabold text-primary-600">404</p>
      <h1 className="mt-3 text-xl font-bold text-slate-900">Không tìm thấy trang này</h1>
      <p className="mt-2 max-w-sm text-slate-600">Đường dẫn có thể đã sai hoặc trang đã được chuyển đi chỗ khác.</p>
      <Link
        href="/"
        className="mt-6 inline-flex rounded-[12px] bg-primary-600 px-5 py-3 font-semibold text-white hover:bg-primary-700"
      >
        Về trang chính
      </Link>
    </main>
  );
}
