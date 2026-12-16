"use client";

import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { useEffect, useState, type ChangeEvent, type FormEvent } from "react";
import { PasswordField, TextField } from "@/components/ui/TextField";
import { ApiError } from "@/lib/api";
import { consumeSessionExpired } from "@/lib/token-storage";
import { login } from "@/services/auth.service";
import { useAuth } from "@/features/auth/AuthProvider";
import { safeRedirect } from "@/features/auth/lib/redirect";
import {
  validateLoginField,
  validateLoginForm,
  type LoginErrors,
  type LoginField,
  type LoginFormValues,
} from "@/features/auth/validation";

const initialValues: LoginFormValues = { email: "", password: "" };

/** Thông báo theo mã lỗi của POST /auth/login (openapi.yaml). */
const loginErrorMessages: Record<string, string> = {
  INVALID_CREDENTIALS: "Email hoặc mật khẩu không đúng. Vui lòng thử lại.",
  ACCOUNT_DISABLED: "Tài khoản của bạn đã bị khoá. Vui lòng liên hệ quản trị viên.",
};

const SESSION_EXPIRED_MESSAGE = "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại để tiếp tục.";

export function LoginForm() {
  const router = useRouter();
  const searchParams = useSearchParams();
  const { signIn } = useAuth();
  const [values, setValues] = useState<LoginFormValues>(initialValues);
  const [remember, setRemember] = useState(true);
  const [errors, setErrors] = useState<LoginErrors>({});
  const [touched, setTouched] = useState<Partial<Record<LoginField, boolean>>>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [formInfo, setFormInfo] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  // Bị đưa về đây vì hết phiên (API trả 401 và không làm mới được token) → giải thích cho người dùng
  useEffect(() => {
    const expired = consumeSessionExpired() || searchParams.get("reason") === "session_expired";
    if (expired) setFormInfo(SESSION_EXPIRED_MESSAGE);
  }, [searchParams]);

  const handleChange = (field: LoginField) => (e: ChangeEvent<HTMLInputElement>) => {
    const next = { ...values, [field]: e.target.value };
    setValues(next);
    setFormError(null);
    setErrors((prev) =>
      touched[field] || prev[field]
        ? { ...prev, [field]: validateLoginField(field, next) }
        : prev,
    );
  };

  const handleBlur = (field: LoginField) => () => {
    setTouched((t) => ({ ...t, [field]: true }));
    setErrors((prev) => ({ ...prev, [field]: validateLoginField(field, values) }));
  };

  async function handleSubmit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    if (submitting) return;

    const clientErrors = validateLoginForm(values);
    setErrors(clientErrors);
    setTouched({ email: true, password: true });
    const firstInvalid = (Object.keys(clientErrors) as LoginField[])[0];
    if (firstInvalid) {
      document.getElementById(`login-${firstInvalid}`)?.focus();
      return;
    }

    setSubmitting(true);
    setFormError(null);
    setFormInfo(null);
    try {
      const tokens = await login({ email: values.email.trim(), password: values.password });
      signIn(tokens, remember);
      // Quay lại trang người dùng định vào trước khi bị yêu cầu đăng nhập
      router.replace(safeRedirect(searchParams.get("redirect")));
    } catch (err) {
      const apiErr = err instanceof ApiError ? err : null;
      const known = apiErr ? loginErrorMessages[apiErr.code] : undefined;
      if (apiErr?.code === "VALIDATION_ERROR" && apiErr.details.length > 0) {
        const fieldErrors: LoginErrors = {};
        const leftovers: string[] = [];
        for (const d of apiErr.details) {
          if (d.field === "email" || d.field === "password") fieldErrors[d.field] = d.message;
          else leftovers.push(d.message);
        }
        setErrors((prev) => ({ ...prev, ...fieldErrors }));
        if (leftovers.length > 0 || Object.keys(fieldErrors).length === 0) {
          setFormError(leftovers.join(" ") || apiErr.message);
        }
      } else {
        setFormError(known ?? apiErr?.message ?? "Đã có lỗi xảy ra. Vui lòng thử lại.");
        if (apiErr?.code === "INVALID_CREDENTIALS") {
          setValues((v) => ({ ...v, password: "" }));
          document.getElementById("login-password")?.focus();
        }
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <form onSubmit={handleSubmit} noValidate className="space-y-5">
      {formError && (
        <div
          role="alert"
          className="flex items-start gap-3 rounded-[12px] border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800"
        >
          <svg viewBox="0 0 20 20" fill="currentColor" className="mt-0.5 size-5 shrink-0 text-danger" aria-hidden="true">
            <path
              fillRule="evenodd"
              d="M8.5 2.9a1.7 1.7 0 0 1 3 0l6.3 11.4A1.7 1.7 0 0 1 16.3 17H3.7a1.7 1.7 0 0 1-1.5-2.6L8.5 2.9ZM10 7a.75.75 0 0 1 .75.75v3.5a.75.75 0 0 1-1.5 0v-3.5A.75.75 0 0 1 10 7Zm0 7.5a1 1 0 1 0 0-2 1 1 0 0 0 0 2Z"
              clipRule="evenodd"
            />
          </svg>
          <span>{formError}</span>
        </div>
      )}

      {formInfo && !formError && (
        <div
          role="status"
          className="flex items-start gap-3 rounded-[12px] border border-primary-200 bg-primary-50 px-4 py-3 text-sm text-primary-800"
        >
          <svg viewBox="0 0 20 20" fill="currentColor" className="mt-0.5 size-5 shrink-0 text-primary-600" aria-hidden="true">
            <path
              fillRule="evenodd"
              d="M18 10a8 8 0 1 1-16 0 8 8 0 0 1 16 0Zm-7-4a1 1 0 1 1-2 0 1 1 0 0 1 2 0ZM9 9a.75.75 0 0 0 0 1.5h.25v3.75a.75.75 0 0 0 1.5 0V9.75A.75.75 0 0 0 10 9H9Z"
              clipRule="evenodd"
            />
          </svg>
          <span>{formInfo}</span>
        </div>
      )}

      <TextField
        id="login-email"
        label="Email"
        type="email"
        inputMode="email"
        placeholder="chien@habitarena.vn"
        autoComplete="email"
        maxLength={150}
        value={values.email}
        onChange={handleChange("email")}
        onBlur={handleBlur("email")}
        error={errors.email}
        disabled={submitting}
      />

      <PasswordField
        id="login-password"
        label="Mật khẩu"
        placeholder="Nhập mật khẩu"
        autoComplete="current-password"
        maxLength={72}
        value={values.password}
        onChange={handleChange("password")}
        onBlur={handleBlur("password")}
        error={errors.password}
        disabled={submitting}
      />

      <div className="flex items-center justify-between gap-3">
        <label className="flex cursor-pointer items-center gap-3 text-[15px] text-slate-700">
          <input
            id="login-remember"
            type="checkbox"
            checked={remember}
            onChange={(e) => setRemember(e.target.checked)}
            disabled={submitting}
            className="size-5 shrink-0 cursor-pointer rounded-md border-slate-300 accent-primary-600"
          />
          Ghi nhớ đăng nhập
        </label>
        {/* Chưa có API khôi phục mật khẩu trong openapi.yaml nên tạm hiện thông báo */}
        <button
          type="button"
          onClick={() =>
            setFormInfo(
              "Chức năng khôi phục mật khẩu đang được phát triển. Vui lòng liên hệ quản trị viên để được hỗ trợ.",
            )
          }
          className="rounded text-[15px] font-semibold text-primary-600 hover:underline focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary-600"
        >
          Quên mật khẩu?
        </button>
      </div>

      <button
        type="submit"
        disabled={submitting}
        className="flex w-full items-center justify-center gap-2 rounded-[12px] bg-primary-600 px-4 py-3.5 text-base font-semibold text-white shadow-lg shadow-primary-600/25 transition hover:bg-primary-700 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary-600 active:scale-[0.99] disabled:cursor-wait disabled:opacity-80"
      >
        {submitting && (
          <svg className="size-5 animate-spin" viewBox="0 0 24 24" fill="none" aria-hidden="true">
            <circle cx="12" cy="12" r="9" stroke="currentColor" strokeOpacity="0.3" strokeWidth="3" />
            <path d="M21 12a9 9 0 0 0-9-9" stroke="currentColor" strokeWidth="3" strokeLinecap="round" />
          </svg>
        )}
        {submitting ? "Đang đăng nhập..." : "Đăng nhập"}
      </button>

      <p className="text-center text-[15px] text-slate-600">
        Chưa có tài khoản?{" "}
        <Link href="/register" className="font-semibold text-primary-600 hover:underline">
          Đăng ký ngay
        </Link>
      </p>
    </form>
  );
}
