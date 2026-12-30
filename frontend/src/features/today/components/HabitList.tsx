import Link from "next/link";
import { TONE_TILE, TodayIcon } from "@/features/today/components/TodayIcons";
import type { TodayHabit } from "@/types/today";

interface HabitListProps {
  habits: TodayHabit[];
  /** Thói quen đang bị cảnh báo sắp mất chuỗi (tô đỏ thanh tiến độ) */
  atRiskId: number | null;
  /** Thói quen được mở từ cảnh báo sắp mất chuỗi, viền nổi bật tới khi check-in xong */
  focusId: number | null;
  /** Id thói quen đang gửi check-in */
  pendingId: number | null;
  /** Chuỗi mới của thói quen vừa check-in, để hiện "🔥" bay lên */
  streakBursts: Record<number, number>;
  onCheckIn: (habit: TodayHabit) => void;
  onShowProgress: (habit: TodayHabit) => void;
  onRestoreStreak: (habit: TodayHabit) => void;
}

/** Danh sách thói quen đến lịch hôm nay; chưa làm xếp trước, đã xong xuống cuối. */
export function HabitList({
  habits,
  atRiskId,
  focusId,
  pendingId,
  streakBursts,
  onCheckIn,
  onShowProgress,
  onRestoreStreak,
}: HabitListProps) {
  const sorted = [...habits].sort((a, b) => Number(a.checkedInToday) - Number(b.checkedInToday));

  return (
    <section aria-labelledby="today-habits-title">
      <div className="mb-4 flex items-center justify-between gap-3">
        <h2 id="today-habits-title" className="text-xl font-bold text-slate-900">
          Thói quen hôm nay
        </h2>
        <Link
          href="/habits"
          className="rounded-full bg-primary-50 px-3 py-1 text-sm font-medium text-primary-700 hover:bg-primary-100"
        >
          {habits.length} thói quen
        </Link>
      </div>

      {habits.length === 0 ? (
        <EmptyHabits />
      ) : (
        <ul className="space-y-3">
          {sorted.map((habit, i) => (
            <li
              key={habit.id}
              id={`habit-${habit.id}`}
              className={`scroll-mt-24 rounded-[16px] motion-safe:animate-fade-up ${
                habit.id === focusId && !habit.checkedInToday ? "ring-3 ring-primary-500" : ""
              }`}
              style={{ animationDelay: `${0.3 + i * 0.06}s` }}
            >
              <HabitRow
                habit={habit}
                atRisk={habit.id === atRiskId}
                pending={habit.id === pendingId}
                streakBurst={streakBursts[habit.id]}
                onCheckIn={onCheckIn}
                onShowProgress={onShowProgress}
                onRestoreStreak={onRestoreStreak}
              />
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}

function HabitRow({
  habit,
  atRisk,
  pending,
  streakBurst,
  onCheckIn,
  onShowProgress,
  onRestoreStreak,
}: {
  habit: TodayHabit;
  atRisk: boolean;
  pending: boolean;
  streakBurst?: number;
  onCheckIn: (habit: TodayHabit) => void;
  onShowProgress: (habit: TodayHabit) => void;
  onRestoreStreak: (habit: TodayHabit) => void;
}) {
  const done = habit.checkedInToday;
  const sessionLabel = habit.activeSessionId !== null ? "Tiếp tục phiên" : "Bắt đầu phiên";
  const pct = Math.min(100, Math.round((habit.currentValue / habit.targetValue) * 100));
  const partial = done && !habit.completedToday;
  const barColor = partial ? "bg-amber-500" : done ? "bg-emerald-500" : atRisk ? "bg-red-500" : "bg-primary-500";
  const valueColor = partial ? "text-amber-700" : done ? "text-emerald-700" : atRisk ? "text-red-600" : "text-slate-600";

  return (
    <div
      className={`group flex items-center gap-3 rounded-[16px] border bg-white p-3.5 shadow-sm transition hover:shadow-md sm:gap-4 sm:p-4 ${
        atRisk ? "border-red-200" : "border-slate-200/80"
      } ${done ? "bg-white/70" : ""}`}
    >
      <span
        className={`inline-flex size-12 shrink-0 items-center justify-center rounded-[14px] transition-transform group-hover:scale-105 sm:size-14 ${TONE_TILE[habit.tone]}`}
      >
        <TodayIcon name={habit.icon} className="size-6 sm:size-7" />
      </span>

      <div className="min-w-0 flex-1">
        <div className="flex flex-wrap items-center gap-x-2 gap-y-1">
          <h3 className={`font-semibold text-slate-900 sm:text-[17px] ${done ? "text-slate-700" : ""}`}>
            {habit.title}
            <span className="text-slate-500"> · {habit.targetValue} {habit.unit}</span>
          </h3>
          <button
            type="button"
            onClick={() => onShowProgress(habit)}
            aria-label={`Chuỗi ${habit.currentStreak} ngày, xem tiến độ ${habit.title}`}
            title="Xem tiến độ"
            className="inline-flex items-center gap-1 rounded-full bg-orange-50 px-2 py-0.5 text-xs font-semibold text-orange-700 ring-1 ring-orange-100 hover:bg-orange-100"
          >
            <span aria-hidden="true">🔥</span>
            {habit.currentStreak} ngày
          </button>
          {habit.restorableStreak > 0 && (
            <button
              type="button"
              onClick={() => onRestoreStreak(habit)}
              aria-label={`Khôi phục chuỗi ${habit.restorableStreak} ngày của ${habit.title}`}
              className="rounded-full bg-primary-50 px-2 py-0.5 text-xs font-semibold text-primary-700 ring-1 ring-primary-100 hover:bg-primary-100"
            >
              Khôi phục {habit.restorableStreak} ngày
            </button>
          )}
        </div>
        <div className="mt-2 flex items-center gap-3">
          <div
            className="h-2 w-full max-w-[18rem] overflow-hidden rounded-full bg-slate-100"
            role="progressbar"
            aria-label={`Tiến độ ${habit.title}`}
            aria-valuemin={0}
            aria-valuemax={habit.targetValue}
            aria-valuenow={habit.currentValue}
          >
            <div
              className={`h-full origin-left rounded-full transition-[width] duration-700 ease-out motion-safe:animate-grow-x ${barColor}`}
              style={{ width: `${pct}%` }}
            />
          </div>
          <span className={`shrink-0 text-sm font-medium ${valueColor}`}>
            {done && !partial ? "Hoàn thành" : `${habit.currentValue}/${habit.targetValue} ${habit.unit}`}
          </span>
        </div>
      </div>

      {(habit.activeSessionId !== null || (habit.sessionBased && !done)) && (
        <Link
          href={`/habits/${habit.id}/session`}
          aria-label={`${sessionLabel} ${habit.title}`}
          className="inline-flex shrink-0 items-center gap-2 rounded-[12px] bg-primary-50 px-3 py-2.5 text-sm font-semibold text-primary-700 transition hover:bg-primary-100 sm:px-4"
        >
          <TodayIcon name="play" className="size-4" strokeWidth={2.2} />
          <span className="hidden sm:inline">{sessionLabel}</span>
        </Link>
      )}

      <div className="relative shrink-0">
        <button
          type="button"
          onClick={() => onCheckIn(habit)}
          disabled={done || pending}
          aria-pressed={done}
          aria-label={done ? `Đã check-in ${habit.title}` : `Check-in ${habit.title}`}
          title={done ? "Đã check-in hôm nay" : "Check-in 1 chạm"}
          className={`inline-flex size-11 items-center justify-center rounded-full border-2 transition sm:size-12 ${
            done
              ? "border-emerald-600 bg-emerald-600 text-white motion-safe:animate-check-pop"
              : "border-slate-300 bg-white text-transparent hover:border-emerald-500 hover:text-emerald-500 focus-visible:text-emerald-500 active:scale-90"
          } ${pending ? "animate-pulse border-emerald-400" : ""} disabled:cursor-default`}
        >
          <TodayIcon name="check" className="size-5.5" strokeWidth={2.6} />
        </button>
        {streakBurst !== undefined && (
          <span
            key={streakBurst}
            aria-hidden="true"
            className="pointer-events-none absolute -top-3 left-1/2 -translate-x-1/2 whitespace-nowrap rounded-full bg-orange-500 px-2 py-0.5 text-xs font-bold text-white opacity-0 shadow motion-safe:animate-xp-float"
          >
            🔥 {streakBurst} ngày
          </span>
        )}
      </div>
    </div>
  );
}

function EmptyHabits() {
  return (
    <div className="rounded-[16px] border border-dashed border-slate-300 bg-white p-8 text-center">
      <p className="text-lg font-semibold text-slate-900">Hôm nay chưa có thói quen nào đến lịch</p>
      <p className="mt-1 text-slate-600">Tạo thói quen đầu tiên để bắt đầu chuỗi.</p>
      <Link
        href="/habits/new"
        className="mt-5 inline-flex rounded-[12px] bg-primary-600 px-5 py-3 font-semibold text-white hover:bg-primary-700"
      >
        Tạo thói quen
      </Link>
    </div>
  );
}
