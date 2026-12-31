"use client";

import { useState, type FormEvent } from "react";
import { Dialog } from "@/components/ui/Dialog";
import { formatClock, suggestedValue } from "@/features/session/duration";
import type { Habit } from "@/types/habit";
import type { FinishSessionRequest } from "@/types/session";

interface FinishDialogProps {
  habit: Habit;
  elapsedSec: number;
  busy: boolean;
  onClose: () => void;
  onConfirm: (request: FinishSessionRequest) => void;
}

/** Xác nhận kết thúc phiên; cho check-in luôn nếu hôm nay đến lịch và chưa check-in. */
export function FinishDialog({ habit, elapsedSec, busy, onClose, onConfirm }: FinishDialogProps) {
  const canCheckIn = habit.dueToday && !habit.checkedInToday;
  const [autoCheckIn, setAutoCheckIn] = useState(canCheckIn);
  const [value, setValue] = useState(() => String(suggestedValue(elapsedSec, habit.unit, habit.targetValue)));
  const [note, setNote] = useState("");

  const achieved = /^\d+$/.test(value.trim()) ? Number(value) : 0;
  const invalid = autoCheckIn && (achieved < 1 || achieved > 2_147_483_647);
  const belowTarget = autoCheckIn && !invalid && achieved < habit.targetValue;

  function submit(e: FormEvent) {
    e.preventDefault();
    if (invalid || busy) return;
    onConfirm(
      autoCheckIn
        ? { autoCheckIn: true, achievedValue: achieved, note: note.trim() || undefined }
        : { autoCheckIn: false },
    );
  }

  return (
    <Dialog title="Kết thúc phiên?" size="sm" onClose={onClose} busy={busy}>
      <form onSubmit={submit} className="flex min-h-0 flex-col">
        <div className="space-y-4 overflow-y-auto px-5 py-5 sm:px-7">
          <p className="text-slate-700">
            Bạn đã tập trung{" "}
            <strong className="font-semibold text-slate-900 tabular-nums">{formatClock(elapsedSec)}</strong> cho “
            {habit.title}”.
          </p>
          {canCheckIn ? (
            <>
              <label className="flex cursor-pointer items-center gap-3 font-medium text-slate-900">
                <input
                  type="checkbox"
                  checked={autoCheckIn}
                  onChange={(e) => setAutoCheckIn(e.target.checked)}
                  className="size-5 accent-primary-600"
                />
                Check-in luôn cho hôm nay
              </label>
              {autoCheckIn && (
                <>
                  <div>
                    <label htmlFor="finish-value" className="text-sm font-medium text-slate-700">
                      Kết quả đạt được ({habit.unit})
                    </label>
                    <input
                      id="finish-value"
                      inputMode="numeric"
                      value={value}
                      onChange={(e) => setValue(e.target.value)}
                      aria-invalid={invalid}
                      aria-describedby="finish-value-hint"
                      className="mt-1.5 w-full rounded-[12px] border border-slate-300 px-4 py-2.5 text-base outline-none focus:border-primary-600 focus:ring-4 focus:ring-primary-100 aria-invalid:border-red-500"
                    />
                    <p
                      id="finish-value-hint"
                      className={`mt-1.5 text-sm ${invalid ? "text-red-600" : belowTarget ? "text-amber-700" : "text-slate-500"}`}
                    >
                      {invalid
                        ? "Nhập số nguyên lớn hơn 0."
                        : belowTarget
                          ? `Chưa đạt mục tiêu ${habit.targetValue} ${habit.unit}: hôm nay sẽ không được tính vào chuỗi, và mỗi ngày chỉ check-in một lần.`
                          : `Mục tiêu: ${habit.targetValue} ${habit.unit}.`}
                    </p>
                  </div>
                  <div>
                    <label htmlFor="finish-note" className="text-sm font-medium text-slate-700">
                      Ghi chú (không bắt buộc)
                    </label>
                    <textarea
                      id="finish-note"
                      rows={2}
                      maxLength={500}
                      value={note}
                      onChange={(e) => setNote(e.target.value)}
                      className="mt-1.5 w-full rounded-[12px] border border-slate-300 px-4 py-2.5 text-base outline-none focus:border-primary-600 focus:ring-4 focus:ring-primary-100"
                    />
                  </div>
                </>
              )}
            </>
          ) : (
            <p className="text-sm text-slate-600">
              {habit.checkedInToday
                ? "Hôm nay bạn đã check-in thói quen này rồi, phiên vẫn được lưu lại."
                : "Hôm nay không có trong lịch của thói quen này nên không check-in, phiên vẫn được lưu lại."}
            </p>
          )}
        </div>
        <div className="flex justify-end gap-3 border-t border-slate-200 bg-slate-50 px-5 py-4 sm:px-7">
          <button
            type="button"
            onClick={onClose}
            disabled={busy}
            className="rounded-[12px] border border-slate-300 bg-white px-5 py-2.5 font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-60"
          >
            Tập trung tiếp
          </button>
          <button
            type="submit"
            disabled={busy || invalid}
            data-autofocus
            className="rounded-[12px] bg-primary-600 px-5 py-2.5 font-semibold text-white hover:bg-primary-700 disabled:opacity-60"
          >
            {busy ? "Đang lưu..." : "Kết thúc"}
          </button>
        </div>
      </form>
    </Dialog>
  );
}
