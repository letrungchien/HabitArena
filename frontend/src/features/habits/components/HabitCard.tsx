import Link from "next/link";
import { lookOf } from "@/features/habits/look";
import { formatDays, periodNote } from "@/features/habits/schedule";
import { TONE_TILE, TodayIcon } from "@/features/today/components/TodayIcons";
import type { Habit, HabitStatus } from "@/types/habit";

interface HabitCardProps {
  habit: Habit;
  /** Hôm nay theo múi giờ người dùng (YYYY-MM-DD) */
  today: string;
  /** Đang gửi yêu cầu đổi trạng thái của thói quen này */
  pending: boolean;
  onEdit: (habit: Habit) => void;
  onChangeStatus: (habit: Habit, status: HabitStatus) => void;
  onArchive: (habit: Habit) => void;
  onShowProgress: (habit: Habit) => void;
  onRestoreStreak: (habit: Habit) => void;
}

/** Một thói quen trong danh sách quản lý: mục tiêu, lịch, chuỗi và các thao tác theo trạng thái. */
export function HabitCard({
  habit,
  today,
  pending,
  onEdit,
  onChangeStatus,
  onArchive,
  onShowProgress,
  onRestoreStreak,
}: HabitCardProps) {
  const look = lookOf(habit.category);
  const active = habit.status === "ACTIVE";
  const note = periodNote(habit.schedule, today);

  return (
    <article
      aria-busy={pending}
      className="flex flex-col gap-4 rounded-[16px] border border-slate-200/80 bg-white p-4 shadow-sm transition hover:shadow-md sm:p-5 xl:flex-row xl:flex-wrap xl:items-center"
    >
      <div className="flex min-w-0 flex-1 items-start gap-4 sm:items-center xl:basis-80">
        <span
          className={`inline-flex size-12 shrink-0 items-center justify-center rounded-[14px] sm:size-14 ${
            active ? TONE_TILE[look.tone] : "bg-slate-100 text-slate-400"
          }`}
        >
          <TodayIcon name={look.icon} className="size-6 sm:size-7" />
        </span>
        <div className="min-w-0 flex-1">
          <div className="flex flex-wrap items-center gap-x-2.5 gap-y-1">
            <h3 className="min-w-0 font-semibold break-words text-slate-900 sm:text-[17px]">{habit.title}</h3>
            <span className="rounded-full bg-primary-50 px-2.5 py-0.5 text-xs font-medium text-primary-700">
              {habit.category.name}
            </span>
          </div>
          <p className="mt-1.5 flex flex-wrap gap-x-5 gap-y-1 text-sm text-slate-600">
            <span>
              Mục tiêu:{" "}
              <strong className="font-semibold text-slate-900">
                {habit.targetValue.toLocaleString("vi-VN")} {habit.unit}/ngày
              </strong>
            </span>
            <span>
              Lịch lặp:{" "}
              <strong className="font-semibold text-slate-900">
                {formatDays(habit.schedule.daysOfWeek)}
              </strong>
            </span>
            {note && <span>{note}</span>}
          </p>
        </div>
      </div>

      <div className="flex flex-wrap items-center gap-2">
        <span className="mr-1 inline-flex items-center gap-1.5 rounded-full bg-orange-50 px-3 py-1.5 text-sm font-semibold text-orange-700 ring-1 ring-orange-100">
          <span aria-hidden="true">🔥</span>
          <span>
            {habit.currentStreak} ngày
            <span className="font-normal"> · kỷ lục {habit.bestStreak}</span>
          </span>
        </span>
        {habit.restorableStreak > 0 && (
          <ActionButton label="Khôi phục chuỗi" habit={habit} disabled={pending} onClick={() => onRestoreStreak(habit)} primary />
        )}
        {active && (
          <Link
            href={`/habits/${habit.id}/session`}
            aria-label={`${habit.activeSessionId !== null ? "Tiếp tục phiên" : "Bắt đầu phiên"} ${habit.title}`}
            className="rounded-[10px] bg-primary-600 px-3 py-2 text-sm font-semibold text-white hover:bg-primary-700 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary-600"
          >
            {habit.activeSessionId !== null ? "Tiếp tục phiên" : "Bắt đầu phiên"}
          </Link>
        )}
        <ActionButton label="Tiến độ" habit={habit} disabled={false} onClick={() => onShowProgress(habit)} />
        {habit.status !== "ARCHIVED" && (
          <>
            <ActionButton label="Chỉnh sửa" habit={habit} disabled={pending} onClick={() => onEdit(habit)} primary />
            <ActionButton
              label={active ? "Tạm dừng" : "Tiếp tục"}
              habit={habit}
              disabled={pending}
              onClick={() => onChangeStatus(habit, active ? "PAUSED" : "ACTIVE")}
            />
            <ActionButton label="Lưu trữ" habit={habit} disabled={pending} onClick={() => onArchive(habit)} />
          </>
        )}
      </div>
    </article>
  );
}

function ActionButton({
  label,
  habit,
  disabled,
  onClick,
  primary = false,
}: {
  label: string;
  habit: Habit;
  disabled: boolean;
  onClick: () => void;
  primary?: boolean;
}) {
  return (
    <button
      type="button"
      aria-label={`${label} ${habit.title}`}
      disabled={disabled}
      onClick={onClick}
      className={`rounded-[10px] px-3 py-2 text-sm font-semibold transition-colors focus-visible:outline-2 focus-visible:outline-primary-600 disabled:cursor-not-allowed disabled:opacity-50 ${
        primary
          ? "bg-primary-50 text-primary-700 hover:bg-primary-100"
          : "bg-slate-100 text-slate-700 hover:bg-slate-200"
      }`}
    >
      {label}
    </button>
  );
}
