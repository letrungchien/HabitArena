// Validation phía client theo US-02.1 (T002) và RegisterRequest (openapi.yaml)

export interface RegisterFormValues {
  displayName: string;
  email: string;
  password: string;
  confirmPassword: string;
  acceptTerms: boolean;
}

export type RegisterField = keyof RegisterFormValues;
export type RegisterErrors = Partial<Record<RegisterField, string>>;

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/;

export function validateRegisterField(
  field: RegisterField,
  values: RegisterFormValues,
): string | undefined {
  switch (field) {
    case "displayName": {
      const name = values.displayName.trim();
      if (!name) return "Vui lòng nhập họ và tên.";
      if (name.length < 2) return "Họ và tên cần ít nhất 2 ký tự.";
      if (name.length > 100) return "Họ và tên tối đa 100 ký tự.";
      return undefined;
    }
    case "email": {
      const email = values.email.trim();
      if (!email) return "Vui lòng nhập email.";
      if (email.length > 150) return "Email tối đa 150 ký tự.";
      if (!EMAIL_PATTERN.test(email)) return "Email không hợp lệ.";
      return undefined;
    }
    case "password": {
      const pw = values.password;
      if (!pw) return "Vui lòng nhập mật khẩu.";
      if (pw.length < 8) return "Mật khẩu cần ít nhất 8 ký tự.";
      if (pw.length > 72) return "Mật khẩu tối đa 72 ký tự.";
      if (!/\p{L}/u.test(pw) || !/\d/.test(pw))
        return "Mật khẩu phải có cả chữ cái và chữ số.";
      return undefined;
    }
    case "confirmPassword": {
      if (!values.confirmPassword) return "Vui lòng nhập lại mật khẩu.";
      if (values.confirmPassword !== values.password)
        return "Mật khẩu nhập lại không khớp.";
      return undefined;
    }
    case "acceptTerms":
      return values.acceptTerms
        ? undefined
        : "Bạn cần đồng ý với Điều khoản sử dụng và Chính sách bảo mật.";
  }
}

export function validateRegisterForm(values: RegisterFormValues): RegisterErrors {
  const errors: RegisterErrors = {};
  (Object.keys(values) as RegisterField[]).forEach((field) => {
    const msg = validateRegisterField(field, values);
    if (msg) errors[field] = msg;
  });
  return errors;
}

/** Độ mạnh mật khẩu 0–4 để hiển thị thanh gợi ý. */
export function passwordStrength(pw: string): number {
  if (!pw) return 0;
  let score = 0;
  if (pw.length >= 8) score++;
  if (/\p{L}/u.test(pw) && /\d/.test(pw)) score++;
  if (/[A-Z]/.test(pw) && /[a-z]/.test(pw)) score++;
  if (/[^\p{L}\d]/u.test(pw) || pw.length >= 12) score++;
  return score;
}

// ---------------------------------------------------------------- Đăng nhập
// Theo LoginRequest (openapi.yaml). Khi đăng nhập chỉ kiểm tra có nhập mật khẩu,
// không áp quy tắc độ mạnh, để tài khoản tạo theo quy tắc cũ vẫn đăng nhập được.

export interface LoginFormValues {
  email: string;
  password: string;
}

export type LoginField = keyof LoginFormValues;
export type LoginErrors = Partial<Record<LoginField, string>>;

export function validateLoginField(
  field: LoginField,
  values: LoginFormValues,
): string | undefined {
  switch (field) {
    case "email": {
      const email = values.email.trim();
      if (!email) return "Vui lòng nhập email.";
      if (!EMAIL_PATTERN.test(email)) return "Email không hợp lệ.";
      return undefined;
    }
    case "password":
      return values.password ? undefined : "Vui lòng nhập mật khẩu.";
  }
}

export function validateLoginForm(values: LoginFormValues): LoginErrors {
  const errors: LoginErrors = {};
  (Object.keys(values) as LoginField[]).forEach((field) => {
    const msg = validateLoginField(field, values);
    if (msg) errors[field] = msg;
  });
  return errors;
}
