"use client";

import { useEffect, useState } from "react";
import { Dialog } from "@/components/ui/Dialog";
import { formatDate, WEEKDAYS } from "@/features/habits/schedule";
import { toApiError } from "@/lib/api";
import { getHabitProgress } from "@/services/check-in.service";
import type { DailyProgress, HabitProgress, ProgressDays } from "@/types/check-in";

const RANGES: ProgressDays[] = [7, 30, 90];

type DayState = "done" | "partial" | "missed" | "pending" | "off";

const DAY_STYLE: Record<DayState, { label: string; mark: string; className: string }> = {
  done: { label: "Đạt mục tiêu", mark: "✓", className: "bg-primary-600 text-white" },
  partial: { label: "Chưa đạt", mark: "–", className: "bg-primary-100 text-primary-800 ring-1 ring-inset ring-primary-200" },
  missed: { label: "Bỏ lỡ", mark: "✕", className: "bg-white text-slate-500 ring-1 ring-inset ring-slate-300" },
  pending: { label: "Hôm nay, chưa check-in", mark: "?", className: "bg-white text-primary-700 ring-2 ring-inset ring-primary-500" },
  off: { label: "Không có lịch", mark: "·", className: "bg-slate-50 text-slate-400" },
};

function stateOf(day: DailyProgress, isToday: boolean): DayState {
  if (day.completed) return "done";
  if (day.achievedValue !== null) return "partial";
  if (!day.due) return "off";
  return isToday ? "pending" : "missed";
}

function describe(day: DailyProgress, state: DayState, unit: string): string {
  const value = day.achievedValue === null ? "" : `: ${day.achievedValue.toLocaleString("vi-VN")} ${unit}`;
  return `${formatDate(day.localDate)}, ${DAY_STYLE[state].label}${value}`;
}

interface ProgressDialogProps {
  habit: { id: number; title: string; unit: string; targetValue: number };
  onClose: () => void;
}

/** Chuỗi, tỷ lệ hoàn thành, lịch check-in và biểu đồ giá trị đạt được của một thói quen (T043, US-06.4). */
export function ProgressDialog({ habit, onClose }: ProgressDialogProps) {
  const [range, setRange] = useState<ProgressDays>(30);
  const [progress, setProgress] = useState<HabitProgress | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    let ignore = false;
    setError(null);
    getHabitProgress(habit.id, range)
      .then((p) => !ignore && setProgress(p))
      .catch((err) => !ignore && setError(toApiError(err).message));
    return () => {
      ignore = true;
    };
  }, [habit.id, range, attempt]);

  return (
    <Dialog title={`Tiến độ · ${habit.title}`} onClose={onClose}>
      <div className="space-y-6 overflow-y-auto px-5 py-5 sm:px-7">
        {error ? (
          <div className="py-8 text-center">
            <p className="text-slate-700">{error}</p>
            <button
              type="button"
              onClick={() => setAttempt((n) => n + 1)}
              className="mt-4 rounded-[12px] bg-primary-600 px-5 py-2.5 font-semibold text-white hover:bg-primary-700"
            >
              Thử lại
            </button>
          </div>
        ) : !progress ? (
          <div className="h-96 animate-pulse rounded-[16px] bg-slate-100" aria-busy="true" aria-label="Đang tải tiến độ" />
        ) : (
          <>
            <dl className="grid grid-cols-2 gap-3 sm:grid-cols-4">
              <Stat label="Chuỗi hiện tại" value={`${progress.currentStreak} ngày`} />
              <Stat label="Kỷ lục" value={`${progress.bestStreak} ngày`} />
              <Stat label="Hoàn thành 7 ngày" value={`${Math.round(progress.completionRate7d * 100)}%`} />
              <Stat label="Hoàn thành 30 ngày" value={`${Math.round(progress.completionRate30d * 100)}%`} />
            </dl>

            <div role="group" aria-label="Khoảng thời gian" className="flex gap-2">
              {RANGES.map((days) => (
                <button
                  key={days}
                  type="button"
                  aria-pressed={range === days}
                  onClick={() => setRange(days)}
                  className={`rounded-[10px] px-3.5 py-2 text-sm font-semibold ${
                    range === days ? "bg-primary-600 text-white" : "bg-slate-100 text-slate-700 hover:bg-slate-200"
                  }`}
                >
                  {days} ngày
                </button>
              ))}
            </div>

            <Calendar days={progress.days} unit={habit.unit} />
            <ValueChart days={progress.days} unit={habit.unit} target={habit.targetValue} />

            <p className="text-sm text-slate-600">
              Tổng từ trước đến nay:{" "}
              <strong className="font-semibold text-slate-900">
                {progress.totalAchievedValue.toLocaleString("vi-VN")} {habit.unit}
              </strong>
            </p>
          </>
        )}
      </div>
    </Dialog>
  );
}

function Stat({ label, value }: { label: string; value: string }) {
  return (
    <div className="rounded-[14px] bg-slate-50 p-3.5">
      <dt className="text-sm text-slate-600">{label}</dt>
      <dd className="mt-1 text-xl font-bold text-slate-900">{value}</dd>
    </div>
  );
}

/** Lịch theo tuần, cột đầu là thứ Hai. Ký hiệu trong ô để không phụ thuộc vào màu. */
function Calendar({ days, unit }: { days: DailyProgress[]; unit: string }) {
  if (days.length === 0) return null;
  const last = days.length - 1;
  const states = days.map((day, i) => stateOf(day, i === last));
  // getUTCDay: Chủ nhật = 0 → đổi sang thứ Hai = 0
  const offset = (new Date(`${days[0].localDate}T00:00:00Z`).getUTCDay() + 6) % 7;
  const legend = (Object.keys(DAY_STYLE) as DayState[]).filter((s) => states.includes(s));

  return (
    <section aria-label="Lịch check-in">
      <h3 className="font-semibold text-slate-900">Lịch check-in</h3>
      <div className="mt-3 grid max-w-md grid-cols-7 gap-1.5">
        {WEEKDAYS.map((d) => (
          <span key={d.value} aria-hidden="true" className="text-center text-xs font-medium text-slate-500">
            {d.short}
          </span>
        ))}
        {days.map((day, i) => {
          const style = DAY_STYLE[states[i]];
          const text = describe(day, states[i], unit);
          return (
            <span
              key={day.localDate}
              role="img"
              aria-label={text}
              title={text}
              style={i === 0 ? { gridColumnStart: offset + 1 } : undefined}
              className={`flex h-10 flex-col items-center justify-center rounded-[8px] text-xs leading-tight ${style.className}`}
            >
              <span>{Number(day.localDate.slice(8))}</span>
              <span className="font-bold">{style.mark}</span>
            </span>
          );
        })}
      </div>
      <ul className="mt-3 flex flex-wrap gap-x-4 gap-y-1.5 text-sm text-slate-600">
        {legend.map((state) => (
          <li key={state} className="inline-flex items-center gap-1.5">
            <span
              aria-hidden="true"
              className={`inline-flex size-5 items-center justify-center rounded-[5px] text-xs font-bold ${DAY_STYLE[state].className}`}
            >
              {DAY_STYLE[state].mark}
            </span>
            {DAY_STYLE[state].label}
          </li>
        ))}
      </ul>
    </section>
  );
}

/** Cột giá trị mỗi ngày so với đường mục tiêu hiện tại; rê chuột hoặc chạm để xem từng ngày. */
function ValueChart({ days, unit, target }: { days: DailyProgress[]; unit: string; target: number }) {
  const [hovered, setHovered] = useState<number | null>(null);
  if (!days.some((d) => d.achievedValue !== null)) return null;

  const last = days.length - 1;
  const max = Math.max(target, ...days.map((d) => d.achievedValue ?? 0)) * 1.1;
  const shown = hovered === null ? null : days[hovered];

  return (
    <section aria-label={`Biểu đồ kết quả mỗi ngày, đơn vị ${unit}`}>
      <div className="flex flex-wrap items-baseline justify-between gap-2">
        <h3 className="font-semibold text-slate-900">Kết quả mỗi ngày ({unit})</h3>
        <p className="text-sm text-slate-600">
          {shown && hovered !== null
            ? describe(shown, stateOf(shown, hovered === last), unit)
            : `Đường nét đứt: mục tiêu ${target.toLocaleString("vi-VN")} ${unit}`}
        </p>
      </div>
      <div className="relative mt-3 h-36 border-b border-slate-300" onPointerLeave={() => setHovered(null)}>
        <div
          aria-hidden="true"
          className="pointer-events-none absolute inset-x-0 z-10 border-t border-dashed border-slate-500"
          style={{ bottom: `${(target / max) * 100}%` }}
        />
        <div className="flex h-full gap-0.5">
          {days.map((day, i) => (
            <div
              key={day.localDate}
              onPointerEnter={() => setHovered(i)}
              onPointerDown={() => setHovered(i)}
              className={`flex h-full min-w-0 flex-1 items-end justify-center ${hovered === i ? "bg-slate-100" : ""}`}
            >
              {day.achievedValue !== null && (
                <div
                  className={`w-full max-w-6 rounded-t-[4px] ${day.completed ? "bg-primary-600" : "bg-primary-200"}`}
                  style={{ height: `max(2px, ${(day.achievedValue / max) * 100}%)` }}
                />
              )}
            </div>
          ))}
        </div>
      </div>
      <div className="mt-1.5 flex justify-between text-xs text-slate-500" aria-hidden="true">
        <span>{formatDate(days[0].localDate)}</span>
        <span>Hôm nay</span>
      </div>
    </section>
  );
}
