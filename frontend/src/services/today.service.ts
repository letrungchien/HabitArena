import { lookOf } from "@/features/habits/look";
import { unitSeconds } from "@/features/session/duration";
import { SAMPLE_CHALLENGES, SAMPLE_COACH_TIP, SAMPLE_LEVEL, SAMPLE_XP } from "@/features/today/mock-data";
import { api, toApiError } from "@/lib/api";
import { getHabitProgress } from "@/services/check-in.service";
import type { SuccessEnvelope } from "@/types/api";
import type { HabitProgress } from "@/types/check-in";
import type { Habit } from "@/types/habit";
import type { TodayHabit, TodayOverview, TodayStats } from "@/types/today";

/**
 * Dữ liệu màn Hôm nay. Thói quen, chuỗi và tỷ lệ hoàn thành lấy từ habit-service.
 * XP, cấp độ, thử thách và gợi ý AI vẫn là dữ liệu mẫu (giao diện có nhãn "Mẫu") cho tới khi có API.
 */
export async function getTodayOverview(): Promise<TodayOverview> {
  let habits: Habit[];
  try {
    const res = await api.get<SuccessEnvelope<Habit[]>>("/habits", { params: { status: "ACTIVE" } });
    habits = res.data.data;
  } catch (err) {
    throw toApiError(err);
  }
  // Một thói quen lỗi tiến độ thì vẫn hiện danh sách, chỉ thiếu số liệu của thói quen đó
  const progress = await Promise.all(habits.map((h) => getHabitProgress(h.id, 7).catch(() => null)));
  return {
    habits: habits.flatMap((h, i) => (h.dueToday || h.checkedInToday ? [toTodayHabit(h, progress[i])] : [])),
    stats: toStats(habits, progress),
    xp: SAMPLE_XP,
    level: SAMPLE_LEVEL,
    challenges: SAMPLE_CHALLENGES,
    coachTip: SAMPLE_COACH_TIP,
  };
}

function toTodayHabit(habit: Habit, progress: HabitProgress | null): TodayHabit {
  const today = progress?.days.at(-1);
  return {
    id: habit.id,
    title: habit.title,
    unit: habit.unit,
    targetValue: habit.targetValue,
    currentValue: habit.checkedInToday ? (today?.achievedValue ?? habit.targetValue) : 0,
    currentStreak: habit.currentStreak,
    restorableStreak: habit.restorableStreak,
    checkedInToday: habit.checkedInToday,
    completedToday: habit.checkedInToday && (today?.completed ?? true),
    sessionBased: unitSeconds(habit.unit) !== null,
    activeSessionId: habit.activeSessionId,
    ...lookOf(habit.category),
  };
}

function toStats(habits: Habit[], progress: (HabitProgress | null)[]): TodayStats {
  const top = habits.reduce<Habit | null>((a, b) => (a && a.currentStreak >= b.currentStreak ? a : b), null);
  const loaded = progress.filter((p) => p !== null);
  const due = loaded.flatMap((p) => p.days).filter((d) => d.due);
  let fullDays = 0;
  for (let i = 0; i < 7; i++) {
    const thatDay = loaded.map((p) => p.days[i]).filter((d) => d.due);
    if (thatDay.length > 0 && thatDay.every((d) => d.completed)) fullDays++;
  }
  return {
    bestStreak: top?.currentStreak ?? 0,
    bestStreakIsRecord: top !== null && top.currentStreak > 0 && top.currentStreak >= top.bestStreak,
    completionRate7d: due.length === 0 ? 0 : due.filter((d) => d.completed).length / due.length,
    completedDays7d: fullDays,
  };
}
