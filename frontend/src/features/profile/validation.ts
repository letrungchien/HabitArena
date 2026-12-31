/** Kiểm tra form hồ sơ phía trình duyệt, cùng quy tắc với server (openapi UpdateProfileRequest). */

export interface ProfileInfoValues {
  displayName: string;
  avatarUrl: string;
}

export type ProfileInfoErrors = Partial<Record<keyof ProfileInfoValues, string>>;

export function validateProfileInfo(values: ProfileInfoValues): ProfileInfoErrors {
  const errors: ProfileInfoErrors = {};
  const name = values.displayName.trim();
  if (!name) errors.displayName = "Vui lòng nhập tên hiển thị.";
  else if (name.length < 2 || name.length > 100)
    errors.displayName = "Tên hiển thị phải từ 2 đến 100 ký tự.";

  const avatar = values.avatarUrl.trim();
  if (avatar) {
    if (avatar.length > 500) errors.avatarUrl = "Đường dẫn ảnh đại diện tối đa 500 ký tự.";
    else if (!isHttpUrl(avatar))
      errors.avatarUrl = "Ảnh đại diện phải là đường dẫn bắt đầu bằng http:// hoặc https://.";
  }
  return errors;
}

function isHttpUrl(value: string): boolean {
  try {
    const url = new URL(value);
    return (url.protocol === "http:" || url.protocol === "https:") && url.hostname.length > 0;
  } catch {
    return false;
  }
}
