import { Suspense } from "react";
import { BottomNav } from "@/components/layout/BottomNav";
import { Header } from "@/components/layout/Header";
import { Sidebar } from "@/components/layout/Sidebar";
import { AuthLoading } from "@/features/auth/components/AuthLoading";
import { RequireAuth } from "@/features/auth/components/RequireAuth";
import { NotificationProvider } from "@/features/notifications/NotificationProvider";

/**
 * Layout cho các màn hình sau đăng nhập.
 * - Desktop (≥ 768px): sidebar trái cố định + header.
 * - Mobile (< 768px): header gọn + menu đáy 5 mục.
 * Mọi trang trong nhóm (main) cần đăng nhập: chưa đăng nhập sẽ bị đưa về /login (T021).
 */
export default function MainLayout({ children }: { children: React.ReactNode }) {
  return (
    <Suspense fallback={<AuthLoading />}>
      <RequireAuth>
        <NotificationProvider>
          <AppShell>{children}</AppShell>
        </NotificationProvider>
      </RequireAuth>
    </Suspense>
  );
}

function AppShell({ children }: { children: React.ReactNode }) {
  return (
    <div className="min-h-dvh">
      <Sidebar />
      <div className="md:pl-64 lg:pl-72">
        <Header />
        <main className="mx-auto w-full max-w-7xl px-4 pt-6 pb-24 sm:px-6 md:pb-10 lg:px-8">
          {children}
        </main>
      </div>
      <BottomNav />
    </div>
  );
}
