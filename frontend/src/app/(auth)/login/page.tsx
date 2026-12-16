import type { Metadata } from "next";
import { AuthTabs } from "@/features/auth/components/AuthTabs";
import { LoginForm } from "@/features/auth/components/LoginForm";

export const metadata: Metadata = {
  title: "Đăng nhập",
};

export default function LoginPage() {
  return (
    <div className="rounded-[16px] border border-slate-200 bg-white p-6 shadow-xl shadow-slate-900/5 sm:p-8">
      <AuthTabs active="login" />
      <h1 className="sr-only">Đăng nhập HabitArena</h1>
      <div className="mt-7">
        <LoginForm />
      </div>
    </div>
  );
}
