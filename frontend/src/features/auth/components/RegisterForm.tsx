"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState, type ChangeEvent, type FormEvent } from "react";
import { PasswordField, TextField } from "@/components/ui/TextField";
import { ApiError } from "@/lib/api";
import { register } from "@/services/auth.service";
import { useAuth } from "@/features/auth/AuthProvider";
import { AuthSubmitButton, AuthSwitchLink, useSetAuthBusy } from "@/features/auth/components/AuthCard";
import { DEFAULT_AFTER_LOGIN } from "@/features/auth/lib/redirect";
import {
  passwordStrength,
  validateRegisterField,
  validateRegisterForm,
  type RegisterErrors,
  type RegisterField,
  type RegisterFormValues,
} from "@/features/auth/validation";
import { DEFAULT_TIMEZONE, prettyTimezone } from "@/features/profile/timezones";

const initialValues: RegisterFormValues = {
  displayName: "",
  email: "",
  password: "",
  confirmPassword: "",
  acceptTerms: false,
};

const strengthLabels = ["", "Yếu", "Trung bình", "Khá", "Mạnh"];
const strengthColors = ["bg-slate-200", "bg-danger", "bg-streak", "bg-amber-400", "bg-success"];

/** Trường lỗi do server trả về (details[].field) có thể khớp với ô nào trên form */
const serverFieldMap: Record<string, RegisterField> = {
  displayName: "displayName",
  email: "email",
  password: "password",
};

export function RegisterForm() {
  const router = useRouter();
  const { signIn } = useAuth();
  const [values, setValues] = useState<RegisterFormValues>(initialValues);
  const [errors, setErrors] = useState<RegisterErrors>({});
  const [touched, setTouched] = useState<Partial<Record<RegisterField, boolean>>>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  // Email vừa bị báo "đã đăng ký" → gợi ý đăng nhập bằng chính email đó
  const [takenEmail, setTakenEmail] = useState<string | null>(null);
  const setBusy = useSetAuthBusy();
  // Tài khoản mới luôn dùng giờ Hà Nội; người dùng ở nơi khác đổi trong trang Hồ sơ
  const timezone = DEFAULT_TIMEZONE;

  function updateField(field: RegisterField, value: string | boolean) {
    const next = { ...values, [field]: value };
    setValues(next);
    setFormError(null);
    // Kiểm tra lại ngay những ô đã chạm (và ô xác nhận khi đổi mật khẩu)
    setErrors((prev) => {
      const updated = { ...prev };
      if (touched[field] || prev[field]) updated[field] = validateRegisterField(field, next);
      if (field === "password" && (touched.confirmPassword || prev.confirmPassword)) {
        updated.confirmPassword = validateRegisterField("confirmPassword", next);
      }
      return updated;
    });
  }

  const handleChange = (field: RegisterField) => (e: ChangeEvent<HTMLInputElement>) =>
    updateField(field, e.target.type === "checkbox" ? e.target.checked : e.target.value);

  const handleBlur = (field: RegisterField) => () => {
    setTouched((t) => ({ ...t, [field]: true }));
    setErrors((prev) => ({ ...prev, [field]: validateRegisterField(field, values) }));
  };

  async function handleSubmit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    if (submitting) return;

    const clientErrors = validateRegisterForm(values);
    setErrors(clientErrors);
    setTouched({ displayName: true, email: true, password: true, confirmPassword: true, acceptTerms: true });
    const firstInvalid = (Object.keys(clientErrors) as RegisterField[])[0];
    if (firstInvalid) {
      document.getElementById(`register-${firstInvalid}`)?.focus();
      return;
    }

    setSubmitting(true);
    setBusy(true);
    setFormError(null);
    setTakenEmail(null);
    try {
      const tokens = await register({
        displayName: values.displayName.trim(),
        email: values.email.trim(),
        password: values.password,
        timezoneIana: timezone,
      });
      signIn(tokens);
      router.replace(DEFAULT_AFTER_LOGIN);
    } catch (err) {
      const apiErr = err instanceof ApiError ? err : null;
      if (apiErr?.code === "EMAIL_ALREADY_EXISTS") {
        setErrors((prev) => ({
          ...prev,
          email: "Email này đã được đăng ký. Hãy đăng nhập hoặc dùng email khác.",
        }));
        setTakenEmail(values.email.trim());
        document.getElementById("register-email")?.focus();
      } else if (apiErr?.code === "VALIDATION_ERROR" && apiErr.details.length > 0) {
        const fieldErrors: RegisterErrors = {};
        const leftovers: string[] = [];
        for (const d of apiErr.details) {
          const f = d.field ? serverFieldMap[d.field] : undefined;
          if (f) fieldErrors[f] = d.message;
          else leftovers.push(d.message);
        }
        setErrors((prev) => ({ ...prev, ...fieldErrors }));
        if (leftovers.length > 0 || Object.keys(fieldErrors).length === 0) {
          setFormError(leftovers.join(" ") || apiErr.message);
        }
      } else {
        setFormError(apiErr?.message ?? "Đã có lỗi xảy ra. Vui lòng thử lại.");
      }
    } finally {
      setSubmitting(false);
      setBusy(false);
    }
  }

  const strength = passwordStrength(values.password);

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

      <TextField
        id="register-displayName"
        label="Họ và tên"
        placeholder="Nguyễn Văn A"
        autoComplete="name"
        maxLength={100}
        value={values.displayName}
        onChange={handleChange("displayName")}
        onBlur={handleBlur("displayName")}
        error={errors.displayName}
        disabled={submitting}
      />

      <TextField
        id="register-email"
        label="Email"
        type="email"
        inputMode="email"
        placeholder="chien@habitarena.vn"
        autoComplete="email"
        maxLength={150}
        value={values.email}
        onChange={handleChange("email")}
        onBlur={handleBlur("email")}
        error={
          takenEmail && errors.email && values.email.trim() === takenEmail ? (
            <span>
              {errors.email}{" "}
              <Link
                href={`/login?email=${encodeURIComponent(takenEmail)}`}
                className="font-semibold text-primary-600 underline-offset-2 hover:underline"
              >
                Đăng nhập bằng email này →
              </Link>
            </span>
          ) : (
            errors.email
          )
        }
        disabled={submitting}
      />
      <div className="space-y-2">
        <PasswordField
          id="register-password"
          label="Mật khẩu"
          placeholder="Tối thiểu 8 ký tự"
          autoComplete="new-password"
          maxLength={72}
          value={values.password}
          onChange={handleChange("password")}
          onBlur={handleBlur("password")}
          error={errors.password}
          hint={!values.password ? "8–72 ký tự, gồm cả chữ cái và chữ số." : undefined}
          disabled={submitting}
        />
        {values.password && (
          <div className="flex items-center gap-3" aria-live="polite">
            <div className="grid flex-1 grid-cols-4 gap-1.5">
              {[1, 2, 3, 4].map((i) => (
                <span
                  key={i}
                  className={`h-1.5 rounded-full transition-colors ${
                    i <= strength ? strengthColors[strength] : "bg-slate-200"
                  }`}
                />
              ))}
            </div>
            <span className="w-20 text-right text-xs font-medium text-slate-500">
              {strengthLabels[strength]}
            </span>
          </div>
        )}
      </div>

      <PasswordField
        id="register-confirmPassword"
        label="Xác nhận mật khẩu"
        placeholder="Nhập lại mật khẩu"
        autoComplete="new-password"
        maxLength={72}
        value={values.confirmPassword}
        onChange={handleChange("confirmPassword")}
        onBlur={handleBlur("confirmPassword")}
        error={errors.confirmPassword}
        disabled={submitting}
      />

      <div className="space-y-1.5">
        <label className="flex cursor-pointer items-start gap-3 text-[15px] leading-relaxed text-slate-700">
          <input
            id="register-acceptTerms"
            type="checkbox"
            checked={values.acceptTerms}
            onChange={handleChange("acceptTerms")}
            disabled={submitting}
            aria-invalid={errors.acceptTerms ? true : undefined}
            aria-describedby={errors.acceptTerms ? "register-acceptTerms-error" : undefined}
            className="mt-1 size-5 shrink-0 cursor-pointer rounded-md border-slate-300 accent-primary-600"
          />
          <span>
            Tôi đồng ý với{" "}
            <Link href="/terms" target="_blank" className="font-semibold text-primary-600 hover:underline">
              Điều khoản sử dụng
            </Link>{" "}
            &amp;{" "}
            <Link href="/privacy" target="_blank" className="font-semibold text-primary-600 hover:underline">
              Chính sách bảo mật
            </Link>
          </span>
        </label>
        {errors.acceptTerms && (
          <p id="register-acceptTerms-error" role="alert" className="flex items-start gap-1.5 pl-8 text-sm text-danger">
            <svg viewBox="0 0 20 20" fill="currentColor" className="mt-0.5 size-4 shrink-0" aria-hidden="true">
              <path
                fillRule="evenodd"
                d="M18 10a8 8 0 1 1-16 0 8 8 0 0 1 16 0Zm-8-5a.75.75 0 0 1 .75.75v4.5a.75.75 0 0 1-1.5 0v-4.5A.75.75 0 0 1 10 5Zm0 10a1 1 0 1 0 0-2 1 1 0 0 0 0 2Z"
                clipRule="evenodd"
              />
            </svg>
            {errors.acceptTerms}
          </p>
        )}
      </div>

      <AuthSubmitButton loading={submitting} label="Tạo tài khoản" loadingLabel="Đang tạo tài khoản..." />

      <p className="text-balance text-center text-xs text-slate-500">
        Múi giờ: <span className="font-medium text-slate-700">{prettyTimezone(timezone)}, GMT+7</span> · đổi được trong Hồ sơ
      </p>

      <p className="text-center text-[15px] text-slate-600">
        Đã có tài khoản?{" "}
        <AuthSwitchLink href="/login" disabled={submitting}>
          Đăng nhập ngay
        </AuthSwitchLink>
      </p>
    </form>
  );
}
