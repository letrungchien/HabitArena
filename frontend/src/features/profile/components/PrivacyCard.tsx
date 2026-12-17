"use client";

import { useState } from "react";
import type { PrivacyLevel, Profile, UpdateProfileRequest } from "@/types/profile";

export const PRIVACY_OPTIONS: { value: PrivacyLevel; title: string; icon: string; description: string }[] = [
  {
    value: "PUBLIC",
    title: "Công khai",
    icon: "🌏",
    description: "Mọi người dùng HabitArena đều xem được hồ sơ và thành tích của bạn.",
  },
  {
    value: "FRIENDS",
    title: "Bạn bè",
    icon: "👥",
    description: "Chỉ những người cùng tham gia thử thách với bạn mới xem được.",
  },
  {
    value: "PRIVATE",
    title: "Riêng tư",
    icon: "🔒",
    description: "Chỉ mình bạn xem được hồ sơ chi tiết.",
  },
];

/** Chọn mức riêng tư; bấm là lưu ngay. */
export function PrivacyCard({
  profile,
  onSave,
}: {
  profile: Profile;
  onSave: (changes: Partial<UpdateProfileRequest>, successText: string) => Promise<unknown>;
}) {
  const [saving, setSaving] = useState<PrivacyLevel | null>(null);

  async function choose(value: PrivacyLevel) {
    if (value === profile.privacyLevel || saving) return;
    setSaving(value);
    const title = PRIVACY_OPTIONS.find((o) => o.value === value)?.title ?? value;
    await onSave({ privacyLevel: value }, `Đã đổi quyền riêng tư sang "${title}".`);
    setSaving(null);
  }

  return (
    <section className="rounded-[var(--radius-card)] border border-slate-200 bg-white p-5 shadow-sm sm:p-6">
      <h3 id="privacy-title" className="text-lg font-bold text-slate-900">Quyền riêng tư</h3>
      <p className="mt-1 text-sm text-slate-600">Ai được xem hồ sơ của bạn.</p>
      <div role="radiogroup" aria-labelledby="privacy-title" className="mt-4 grid gap-3">
        {PRIVACY_OPTIONS.map((option) => {
          const selected = profile.privacyLevel === option.value;
          return (
            <button
              key={option.value}
              type="button"
              role="radio"
              aria-checked={selected}
              disabled={saving !== null}
              onClick={() => choose(option.value)}
              className={`flex items-start gap-3 rounded-[12px] border p-4 text-left transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary-600 disabled:cursor-wait ${
                selected
                  ? "border-primary-600 bg-primary-50"
                  : "border-slate-200 bg-white hover:border-slate-300 hover:bg-slate-50"
              }`}
            >
              <span className="text-xl" aria-hidden="true">{option.icon}</span>
              <span className="flex-1">
                <span className="block font-semibold text-slate-900">
                  {option.title}
                  {saving === option.value && <span className="ml-2 text-sm font-normal text-slate-500">Đang lưu...</span>}
                </span>
                <span className="mt-0.5 block text-sm text-slate-600">{option.description}</span>
              </span>
              <span
                aria-hidden="true"
                className={`mt-1 flex size-5 shrink-0 items-center justify-center rounded-full border-2 ${
                  selected ? "border-primary-600" : "border-slate-300"
                }`}
              >
                {selected && <span className="size-2.5 rounded-full bg-primary-600" />}
              </span>
            </button>
          );
        })}
      </div>
    </section>
  );
}
