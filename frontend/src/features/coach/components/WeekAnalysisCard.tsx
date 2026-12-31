import { CoachCard } from "@/features/coach/components/CoachCard";
import { formatDate, WEEKDAYS } from "@/features/habits/schedule";
import { TodayIcon, type TodayIconName } from "@/features/today/components/TodayIcons";
import type { DailyProgress, HabitProgress } from "@/types/check-in";
import type { Habit } from "@/types/habit";

type DayState = "done" | "partial" | "missed" | "pending" | "off";

const STATE: Record<DayState, { label: string; bar: string; text: string }> = {
  done: { label: "Đạt mục tiêu", bar: "bg-primary-600", text: "text-slate-700" },
  partial: { label: "Chưa đạt mục tiêu", bar: "bg-primary-200", text: "text-slate-700" },
  missed: { label: "Bỏ lỡ", bar: "bg-red-200", text: "font-bold text-red-700" },
  pending: { label: "Hôm nay, chưa check-in", bar: "bg-slate-300", text: "font-bold text-primary-700" },
  off: { label: "Không có lịch", bar: "bg-slate-200", text: "text-slate-500" },
};

function stateOf(day: DailyProgress, isToday: boolean): DayState {
  if (day.completed) return "done";
  if (day.achievedValue !== null) return "partial";
  if (!day.due) return "off";
  return isToday ? "pending" : "missed";
}

/** T2 → CN của một ngày YYYY-MM-DD. */
function weekdayOf(isoDate: string) {
  // getUTCDay: Chủ nhật = 0 → đổi sang thứ Hai = 0
  return WEEKDAYS[(new Date(`${isoDate}T00:00:00Z`).getUTCDay() + 6) % 7];
}

/** Kết quả 7 ngày gần nhất, tính từ check-in thật chứ không phải lời của AI. */
export function WeekAnalysisCard({ habit, progress }: { habit: Habit; progress: HabitProgress }) {
  const last = progress.days.length - 1;
  const days = progress.days.map((day, i) => ({ ...day, state: stateOf(day, i === last), weekday: weekdayOf(day.localDate) }));
  // Hôm nay chưa check-in thì chưa tính là bỏ lỡ
  const due = days.filter((d) => d.due && d.state !== "pending");
  const done = due.filter((d) => d.completed).length;
  const failed = due.filter((d) => !d.completed);
  const max = Math.max(habit.targetValue, ...days.map((d) => d.achievedValue ?? 0));

  return (
    <CoachCard
      id="coach-week-title"
      icon="trend"
      title="7 ngày vừa qua"
      subtitle={`Thói quen: ${habit.title}`}
      aside={
        due.length > 0 && (
          <span className="shrink-0 rounded-full bg-primary-100 px-3 py-1 text-sm font-bold text-primary-700">
            {Math.round((done / due.length) * 100)}%
          </span>
        )
      }
    >
      <ul className="flex h-44 gap-2 rounded-[14px] bg-primary-50/60 px-3 pt-4 pb-3 sm:px-4" aria-label="Kết quả từng ngày">
        {days.map((day) => {
          const value =
            day.achievedValue === null ? "" : `: ${day.achievedValue.toLocaleString("vi-VN")} ${habit.unit}`;
          const text = `${day.weekday.label} ${formatDate(day.localDate)}, ${STATE[day.state].label}${value}`;
          return (
            <li key={day.localDate} title={text} className="flex min-w-0 flex-1 flex-col items-center gap-2">
              <span className="sr-only">{text}</span>
              <span aria-hidden="true" className="flex w-full flex-1 items-end justify-center">
                <span
                  className={`w-full max-w-9 rounded-t-[6px] ${STATE[day.state].bar}`}
                  style={{ height: `max(6px, ${((day.achievedValue ?? 0) / max) * 100}%)` }}
                />
              </span>
              <span aria-hidden="true" className={`text-xs ${STATE[day.state].text}`}>
                {day.weekday.short}
              </span>
            </li>
          );
        })}
      </ul>

      <ul className="mt-4 space-y-3">
        <Fact icon="check" tone="bg-emerald-100 text-emerald-700">
          {due.length > 0 ? `Hoàn thành ${done}/${due.length} ngày đến lịch` : "Chưa có ngày đến lịch nào đã qua"}
        </Fact>
        {failed.length > 0 && (
          <Fact icon="alert" tone="bg-red-100 text-red-700">
            Chưa đạt: {failed.map((d) => d.weekday.short).join(", ")}
          </Fact>
        )}
        <Fact icon="flame" tone="bg-orange-100 text-orange-700">
          {progress.currentStreak > 0 ? `Chuỗi hiện tại ${progress.currentStreak} ngày` : "Chưa có chuỗi ngày nào"}
        </Fact>
      </ul>
    </CoachCard>
  );
}

function Fact({ icon, tone, children }: { icon: TodayIconName; tone: string; children: React.ReactNode }) {
  return (
    <li className="flex items-center gap-3 rounded-[14px] bg-primary-50/60 p-3.5 font-medium text-slate-900">
      <span className={`inline-flex size-9 shrink-0 items-center justify-center rounded-[10px] ${tone}`}>
        <TodayIcon name={icon} className="size-5" strokeWidth={2} />
      </span>
      <span className="min-w-0">{children}</span>
    </li>
  );
}
