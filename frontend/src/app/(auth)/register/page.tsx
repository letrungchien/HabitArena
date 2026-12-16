import type { Metadata } from "next";
import { AuthTabs } from "@/features/auth/components/AuthTabs";
import { RegisterForm } from "@/features/auth/components/RegisterForm";

export const metadata: Metadata = {
  title: "Đăng ký",
};

export default function RegisterPage() {
  return (
    <div className="rounded-[16px] border border-slate-200 bg-white p-6 shadow-xl shadow-slate-900/5 sm:p-8">
      <AuthTabs active="register" />
      <h1 className="sr-only">Đăng ký tài khoản HabitArena</h1>
      <div className="mt-7">
        <RegisterForm />
      </div>
    </div>
  );
}
