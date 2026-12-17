"use client";

import { useId, useState } from "react";
import { Toggle } from "@/components/ui/Toggle";
import type { Profile, UpdateProfileRequest } from "@/types/profile";
import { prettyTimezone } from "@/features/profile/timezones";

const HOURS = Array.from({ length: 24 }, (_, h) => h);

export function formatHour(hour: number): string {
  return `${String(hour).padStart(2, "0")}:00`;
}

/** Bật/tắt nhắc nhở và chọn giờ nhắc (theo múi giờ trong hồ sơ). Đổi là lưu ngay. */
export function ReminderCard({
  profile,
  onSave,
}: {
  profile: Profile;
  onSave: (changes: Partial<UpdateProfileRequest>, successText: string) => Promise<unknown>;
}) {
  const [saving, setSaving] = useState(false);
  const titleId = useId();
  const descId = useId();
  const selectId = useId();

  async function save(changes: Partial<UpdateProfileRequest>, text: string) {
    setSaving(true);
    await onSave(changes, text);
    setSaving(false);
  }

  return (
    <section className="rounded-[var(--radius-card)] border border-slate-200 bg-white p-5 shadow-sm sm:p-6">
      <h3 className="text-lg font-bold text-slate-900">Nhắc nhở</h3>

      <div className="mt-4 flex items-center gap-4 rounded-[12px] bg-primary-50/60 p-4">
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" className="size-7 shrink-0 text-primary-600" aria-hidden="true">
          <path d="M6 16V11a6 6 0 1 1 12 0v5l1.5 2h-15L6 16Z" strokeLinejoin="round" />
          <path d="M10 20.5a2 2 0 0 0 4 0" />
        </svg>
        <div className="min-w-0 flex-1">
          <p id={titleId} className="font-semibold text-slate-900">Thông báo nhắc nhở</p>
          <p id={descId} className="text-sm text-slate-600">Nhắc khi còn thói quen chưa check-in trong ngày</p>
        </div>
        <Toggle
          checked={profile.reminderEnabled}
          disabled={saving}
          labelledBy={titleId}
          describedBy={descId}
          onChange={(on) => save({ reminderEnabled: on }, on ? "Đã bật nhắc nhở." : "Đã tắt nhắc nhở.")}
        />
      </div>

      <div className="mt-4">
        <label htmlFor={selectId} className="block text-sm font-semibold text-slate-900">
          Giờ nhắc mỗi ngày
        </label>
        <select
          id={selectId}
          value={profile.reminderHour}
          disabled={saving || !profile.reminderEnabled}
          onChange={(e) => {
            const hour = Number(e.target.value);
            save({ reminderHour: hour }, `Sẽ nhắc lúc ${formatHour(hour)} mỗi ngày.`);
          }}
          className="mt-1.5 block w-full rounded-[12px] border border-slate-300 bg-white px-4 py-3 text-[15px] text-slate-900 outline-none hover:border-slate-400 focus:border-primary-600 focus:ring-4 focus:ring-primary-100 disabled:cursor-not-allowed disabled:bg-slate-50 disabled:text-slate-400"
        >
          {HOURS.map((h) => (
            <option key={h} value={h}>
              {formatHour(h)}
            </option>
          ))}
        </select>
        <p className="mt-1.5 text-xs text-slate-500">
          {profile.reminderEnabled
            ? `Tính theo giờ ${prettyTimezone(profile.timezoneIana)}. Đổi múi giờ thì giờ nhắc đi theo múi giờ mới.`
            : "Bật nhắc nhở để chọn giờ."}
        </p>
      </div>
    </section>
  );
}
