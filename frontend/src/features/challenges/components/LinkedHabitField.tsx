"use client";

import Link from "next/link";
import { SelectField } from "@/components/ui/SelectField";
import type { Habit } from "@/types/habit";

interface LinkedHabitFieldProps {
  /** Mọi thói quen của tôi; chỉ thói quen đang hoạt động mới chọn được */
  habits: Habit[];
  value: string;
  onChange: (habitId: string) => void;
  error?: string;
  disabled: boolean;
  /** Cho phép bỏ trống (chủ thử thách lúc tạo) */
  optional?: boolean;
}

/** Chọn thói quen dùng để tính XP trong thử thách. */
export function LinkedHabitField({ habits, value, onChange, error, disabled, optional = false }: LinkedHabitFieldProps) {
  const active = habits.filter((h) => h.status === "ACTIVE");

  if (active.length === 0) {
    return (
      <p className="rounded-[12px] bg-amber-50 px-4 py-3 text-sm text-amber-900">
        Bạn chưa có thói quen nào đang hoạt động để gắn vào thử thách
        {optional ? ", bạn có thể gắn sau. " : ". "}
        <Link href="/habits/new" className="font-semibold underline">
          Tạo thói quen
        </Link>
      </p>
    );
  }

  return (
    <div className="space-y-1.5">
      <SelectField
        label={optional ? "Thói quen của bạn (không bắt buộc)" : "Thói quen của bạn"}
        value={value}
        onChange={(e) => onChange(e.target.value)}
        error={error}
        disabled={disabled}
      >
        <option value="" disabled={!optional}>
          {optional ? "Chưa gắn" : "Chọn thói quen"}
        </option>
        {active.map((h) => (
          <option key={h.id} value={h.id}>
            {h.title}
          </option>
        ))}
      </SelectField>
      <p className="text-xs text-slate-500">Mỗi lần check-in thói quen này, bạn được cộng XP trong thử thách.</p>
    </div>
  );
}
