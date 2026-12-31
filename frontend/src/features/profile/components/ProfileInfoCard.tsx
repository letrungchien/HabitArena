"use client";

import { useState, type FormEvent } from "react";
import { TextField } from "@/components/ui/TextField";
import type { ApiError } from "@/lib/api";
import type { Profile, UpdateProfileRequest } from "@/types/profile";
import { ProfileAvatar } from "@/features/profile/components/ProfileAvatar";
import { PRIVACY_OPTIONS } from "@/features/profile/components/PrivacyCard";
import {
  validateProfileInfo,
  type ProfileInfoErrors,
  type ProfileInfoValues,
} from "@/features/profile/validation";
import { currentTimeIn, prettyTimezone } from "@/features/profile/timezones";

type SaveFn = (changes: Partial<UpdateProfileRequest>, successText: string) => Promise<ApiError | null>;

/** Thẻ đầu trang: ảnh, tên, email; bấm "Chỉnh sửa hồ sơ" để sửa tên hiển thị và ảnh đại diện. */
export function ProfileInfoCard({ profile, onSave }: { profile: Profile; onSave: SaveFn }) {
  const [editing, setEditing] = useState(false);
  const privacy = PRIVACY_OPTIONS.find((o) => o.value === profile.privacyLevel);

  return (
    <section className="rounded-[var(--radius-card)] border border-slate-200 bg-white p-5 shadow-sm sm:p-8">
      <div className="flex flex-col gap-5 sm:flex-row sm:items-center">
        <ProfileAvatar name={profile.displayName} url={profile.avatarUrl} />
        <div className="min-w-0 flex-1">
          <div className="flex flex-wrap items-center gap-2">
            <h2 className="truncate text-2xl font-bold text-slate-900 sm:text-[28px]">
              {profile.displayName}
            </h2>
            {profile.role === "SYSTEM_ADMIN" && (
              <span className="rounded-full bg-primary-50 px-3 py-1 text-xs font-semibold text-primary-700">
                Quản trị viên
              </span>
            )}
          </div>
          <p className="mt-1 flex items-center gap-2 truncate text-slate-600">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" className="size-4 shrink-0" aria-hidden="true">
              <rect x="3" y="5" width="18" height="14" rx="2" />
              <path d="m3.5 6.5 8.5 6 8.5-6" />
            </svg>
            <span className="truncate">{profile.email}</span>
          </p>
          <div className="mt-3 flex flex-wrap gap-2 text-sm">
            <span className="rounded-full bg-slate-100 px-3 py-1 text-slate-700">
              🕒 {prettyTimezone(profile.timezoneIana)} · {currentTimeIn(profile.timezoneIana)}
            </span>
            {privacy && (
              <span className="rounded-full bg-slate-100 px-3 py-1 text-slate-700">
                {privacy.icon} {privacy.title}
              </span>
            )}
          </div>
        </div>
        {!editing && (
          <button
            type="button"
            onClick={() => setEditing(true)}
            className="inline-flex items-center justify-center gap-2 rounded-[12px] bg-primary-600 px-5 py-3 font-semibold text-white shadow-sm hover:bg-primary-700 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary-600"
          >
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" className="size-5" aria-hidden="true">
              <path d="M4 20h4L19 9l-4-4L4 16v4Z" strokeLinejoin="round" />
            </svg>
            Chỉnh sửa hồ sơ
          </button>
        )}
      </div>

      {editing && (
        <EditInfoForm profile={profile} onSave={onSave} onClose={() => setEditing(false)} />
      )}
    </section>
  );
}

function EditInfoForm({
  profile,
  onSave,
  onClose,
}: {
  profile: Profile;
  onSave: SaveFn;
  onClose: () => void;
}) {
  const [values, setValues] = useState<ProfileInfoValues>({
    displayName: profile.displayName,
    avatarUrl: profile.avatarUrl ?? "",
  });
  const [errors, setErrors] = useState<ProfileInfoErrors>({});
  const [submitting, setSubmitting] = useState(false);

  function update(field: keyof ProfileInfoValues, value: string) {
    const next = { ...values, [field]: value };
    setValues(next);
    if (errors[field]) setErrors((prev) => ({ ...prev, [field]: validateProfileInfo(next)[field] }));
  }

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    const found = validateProfileInfo(values);
    setErrors(found);
    if (Object.keys(found).length > 0) return;

    setSubmitting(true);
    const error = await onSave(
      { displayName: values.displayName.trim(), avatarUrl: values.avatarUrl.trim() || null },
      "Đã lưu thông tin hồ sơ.",
    );
    setSubmitting(false);
    if (!error) {
      onClose();
      return;
    }
    // Lỗi theo từng ô do server trả về
    const fromServer: ProfileInfoErrors = {};
    for (const d of error.details) {
      if (d.field === "displayName" || d.field === "avatarUrl") fromServer[d.field] = d.message;
    }
    setErrors(fromServer);
  }

  return (
    <form onSubmit={handleSubmit} noValidate className="mt-6 border-t border-slate-100 pt-6">
      <div className="grid gap-5 md:grid-cols-2">
        <TextField
          label="Tên hiển thị"
          value={values.displayName}
          onChange={(e) => update("displayName", e.target.value)}
          error={errors.displayName}
          hint="Từ 2 đến 100 ký tự. Mọi người trong thử thách sẽ thấy tên này."
          maxLength={100}
          autoComplete="nickname"
          disabled={submitting}
        />
        <TextField
          label="Ảnh đại diện (đường dẫn)"
          type="url"
          inputMode="url"
          placeholder="https://..."
          value={values.avatarUrl}
          onChange={(e) => update("avatarUrl", e.target.value)}
          error={errors.avatarUrl}
          hint="Dán đường dẫn ảnh bắt đầu bằng https://. Để trống nếu không dùng ảnh."
          maxLength={500}
          disabled={submitting}
        />
      </div>
      <div className="mt-6 flex flex-col-reverse gap-3 sm:flex-row sm:justify-end">
        <button
          type="button"
          onClick={onClose}
          disabled={submitting}
          className="rounded-[12px] border border-slate-300 bg-white px-5 py-3 font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-60"
        >
          Hủy
        </button>
        <button
          type="submit"
          disabled={submitting}
          className="rounded-[12px] bg-primary-600 px-5 py-3 font-semibold text-white hover:bg-primary-700 disabled:cursor-not-allowed disabled:opacity-60"
        >
          {submitting ? "Đang lưu..." : "Lưu thay đổi"}
        </button>
      </div>
    </form>
  );
}
