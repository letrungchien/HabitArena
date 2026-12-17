import { TodayIcon } from "@/features/today/components/TodayIcons";
import type { TodayHabit } from "@/types/today";

interface StreakAlertProps {
  /** Thói quen có chuỗi dài nhất chưa check-in; null = không có gì sắp mất */
  habit: TodayHabit | null;
  timeLeft: string;
  allDone: boolean;
  onCheckIn: (habit: TodayHabit) => void;
  busy: boolean;
}

/** Băng cảnh báo sắp mất chuỗi (đếm ngược tới nửa đêm giờ địa phương), hoặc lời khen khi xong hết. */
export function StreakAlert({ habit, timeLeft, allDone, onCheckIn, busy }: StreakAlertProps) {
  if (allDone) {
    return (
      <div
        role="status"
        className="flex items-center gap-4 rounded-[16px] border border-emerald-200 bg-emerald-50 p-4 motion-safe:animate-fade-up sm:p-5"
      >
        <span className="inline-flex size-11 shrink-0 items-center justify-center rounded-[12px] bg-emerald-500 text-white motion-safe:animate-check-pop">
          <TodayIcon name="check" className="size-6" strokeWidth={2.5} />
        </span>
        <p className="font-semibold text-emerald-800">
          Tất cả chuỗi đã an toàn hôm nay. Hẹn gặp lại ngày mai nhé!
        </p>
      </div>
    );
  }

  if (!habit) return null;

  return (
    <div
      role="alert"
      className="flex flex-col gap-4 rounded-[16px] border border-red-200 bg-red-50 p-4 shadow-sm motion-safe:animate-fade-up sm:flex-row sm:items-center sm:p-5"
      style={{ animationDelay: "0.25s" }}
    >
      <div className="flex min-w-0 flex-1 items-center gap-4">
        <span className="inline-flex size-11 shrink-0 items-center justify-center rounded-[12px] bg-red-600 text-white motion-safe:animate-pulse-ring">
          <TodayIcon name="alert" className="size-6" strokeWidth={2} />
        </span>
        <p className="font-semibold text-red-800">
          Thói quen &lsquo;{habit.title} {habit.targetValue} {habit.unit}&rsquo; sắp mất chuỗi{" "}
          {habit.currentStreak} ngày
          <span className="font-medium text-red-700"> · còn {timeLeft} trước nửa đêm</span>
        </p>
      </div>
      <button
        type="button"
        onClick={() => onCheckIn(habit)}
        disabled={busy}
        className="shrink-0 rounded-[12px] bg-red-600 px-5 py-3 font-semibold text-white shadow-sm transition hover:bg-red-700 active:scale-[0.98] disabled:opacity-60"
      >
        {busy ? "Đang check-in..." : "Check-in ngay"}
      </button>
    </div>
  );
}
