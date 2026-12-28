"use client";

import { useState } from "react";
import { Dialog } from "@/components/ui/Dialog";
import { toApiError } from "@/lib/api";
import { restoreStreak } from "@/services/habit.service";
import type { Habit } from "@/types/habit";

interface RestoreStreakDialogProps {
  habit: Pick<Habit, "id" | "title" | "restorableStreak">;
  onClose: () => void;
  onRestored: (habit: Habit) => void;
}

/** Xác nhận khôi phục chuỗi: mỗi thói quen chỉ có một lượt và không hoàn tác được. */
export function RestoreStreakDialog({ habit, onClose, onRestored }: RestoreStreakDialogProps) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function confirm() {
    setBusy(true);
    setError(null);
    try {
      onRestored(await restoreStreak(habit.id));
    } catch (err) {
      setError(toApiError(err).message);
      setBusy(false);
    }
  }

  return (
    <Dialog title="Khôi phục chuỗi?" size="sm" onClose={onClose} busy={busy}>
      <div className="space-y-3 px-5 py-5 text-slate-700 sm:px-7">
        <p>
          Chuỗi của <strong className="font-semibold break-words text-slate-900">{habit.title}</strong> sẽ trở lại{" "}
          <strong className="font-semibold text-slate-900">{habit.restorableStreak} ngày</strong>.
        </p>
        <p className="text-sm text-slate-600">
          Mỗi thói quen chỉ được khôi phục một lần. Ngày đã bỏ lỡ vẫn tính là bỏ lỡ trong lịch và tỷ lệ hoàn thành.
        </p>
        {error && (
          <p role="alert" className="text-sm font-medium text-red-700">
            {error}
          </p>
        )}
      </div>
      <div className="flex justify-end gap-3 border-t border-slate-200 bg-slate-50 px-5 py-4 sm:px-7">
        <button
          type="button"
          onClick={onClose}
          disabled={busy}
          data-autofocus
          className="rounded-[12px] border border-slate-300 bg-white px-5 py-2.5 font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-60"
        >
          Để sau
        </button>
        <button
          type="button"
          onClick={confirm}
          disabled={busy}
          className="rounded-[12px] bg-primary-600 px-5 py-2.5 font-semibold text-white hover:bg-primary-700 disabled:opacity-60"
        >
          {busy ? "Đang khôi phục..." : "Khôi phục"}
        </button>
      </div>
    </Dialog>
  );
}
