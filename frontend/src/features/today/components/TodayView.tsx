"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
import { Toast, useToast } from "@/components/ui/Toast";
import { useAuth } from "@/features/auth/AuthProvider";
import { detectBrowserTimezone } from "@/features/profile/timezones";
import { HabitList } from "@/features/today/components/HabitList";
import { ChallengesCard, CoachCard } from "@/features/today/components/SidePanels";
import { StatCards } from "@/features/today/components/StatCards";
import { StreakAlert } from "@/features/today/components/StreakAlert";
import { TodayHero } from "@/features/today/components/TodayHero";
import {
  clockIn,
  formatToday,
  greetingFor,
  timeUntilMidnight,
  useNow,
} from "@/features/today/time";
import { toApiError } from "@/lib/api";
import { getMyProfile } from "@/services/profile.service";
import { checkInToday, getTodayOverview } from "@/services/today.service";
import type { TodayHabit, TodayOverview } from "@/types/today";

/**
 * Màn hình Hôm nay (T031): lời chào theo giờ địa phương, tiến độ ngày, cảnh báo sắp mất chuỗi,
 * danh sách thói quen đến lịch với check-in 1 chạm, thử thách đang tham gia và gợi ý AI Coach.
 *
 * Tên và múi giờ lấy từ phiên đăng nhập / Hồ sơ thật; phần thói quen, thử thách hiện là
 * dữ liệu mẫu trong today.service.ts cho tới khi habit-service và challenge-service có API.
 */
export function TodayView() {
  const { user } = useAuth();
  const now = useNow();
  const { toast, show, dismiss } = useToast();

  const [overview, setOverview] = useState<TodayOverview | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [timezone, setTimezone] = useState<string | null>(null);
  const [profileName, setProfileName] = useState<string | null>(null);
  const [pendingId, setPendingId] = useState<number | null>(null);
  const [xpBursts, setXpBursts] = useState<Record<number, number>>({});

  const load = useCallback(async () => {
    setLoadError(null);
    try {
      setOverview(await getTodayOverview());
    } catch (err) {
      setLoadError(toApiError(err).message);
    }
  }, []);

  useEffect(() => {
    void load();
    // Múi giờ quyết định "hôm nay" và giờ nửa đêm; lỗi thì dùng múi giờ trình duyệt
    getMyProfile()
      .then((p) => {
        setTimezone(p.timezoneIana);
        setProfileName(p.displayName);
      })
      .catch(() => setTimezone(detectBrowserTimezone()));
  }, [load]);

  const tz = timezone ?? detectBrowserTimezone();
  const habits = useMemo(() => overview?.habits ?? [], [overview]);
  const doneCount = habits.filter((h) => h.checkedInToday).length;
  const allDone = habits.length > 0 && doneCount === habits.length;

  /** Thói quen chưa check-in có chuỗi dài nhất → dễ tiếc nhất nếu mất. */
  const atRisk = useMemo(
    () =>
      habits
        .filter((h) => !h.checkedInToday && h.currentStreak > 0)
        .sort((a, b) => b.currentStreak - a.currentStreak)[0] ?? null,
    [habits],
  );

  const handleCheckIn = useCallback(
    async (habit: TodayHabit) => {
      if (habit.checkedInToday || pendingId !== null) return;
      setPendingId(habit.id);
      try {
        const result = await checkInToday(habit);
        setOverview((prev) => {
          if (!prev) return prev;
          const habitsNext = prev.habits.map((h) =>
            h.id === habit.id
              ? {
                  ...h,
                  checkedInToday: true,
                  currentValue: Math.max(h.currentValue, h.targetValue),
                  currentStreak: result.currentStreak,
                }
              : h,
          );
          let { level, totalXp, levelStartXp, nextLevelXp } = prev.level;
          totalXp += result.xpGained;
          while (totalXp >= nextLevelXp) {
            level += 1;
            const span = nextLevelXp - levelStartXp;
            levelStartXp = nextLevelXp;
            nextLevelXp += span;
          }
          return {
            ...prev,
            habits: habitsNext,
            stats: {
              ...prev.stats,
              weeklyXp: prev.stats.weeklyXp + result.xpGained,
              bestStreak: Math.max(prev.stats.bestStreak, result.currentStreak),
            },
            level: { level, totalXp, levelStartXp, nextLevelXp },
          };
        });
        setXpBursts((prev) => ({ ...prev, [habit.id]: result.xpGained }));
        show(
          "success",
          `Đã check-in “${habit.title}” · chuỗi ${result.currentStreak} ngày 🔥 +${result.xpGained} XP`,
        );
      } catch (err) {
        show("error", toApiError(err).message);
      } finally {
        setPendingId(null);
      }
    },
    [pendingId, show],
  );

  if (loadError) {
    return (
      <section className="rounded-[var(--radius-card)] border border-red-200 bg-white p-8 text-center">
        <p className="text-lg font-semibold text-slate-900">Không tải được dữ liệu hôm nay</p>
        <p className="mt-2 text-slate-600">{loadError}</p>
        <button
          type="button"
          onClick={load}
          className="mt-5 rounded-[12px] bg-primary-600 px-5 py-3 font-semibold text-white hover:bg-primary-700"
        >
          Thử lại
        </button>
      </section>
    );
  }

  if (!overview) return <TodaySkeleton />;

  const { hour, minute } = clockIn(tz, now);
  const clock = `${String(hour).padStart(2, "0")}:${String(minute).padStart(2, "0")}`;

  return (
    <div className="space-y-6">
      <TodayHero
        greeting={greetingFor(hour)}
        name={profileName ?? user?.displayName ?? "bạn"}
        dateLabel={formatToday(tz, now)}
        timezone={tz}
        clock={clock}
        level={overview.level}
        doneCount={doneCount}
        totalCount={habits.length}
      />

      <StatCards stats={overview.stats} doneCount={doneCount} totalCount={habits.length} />

      <StreakAlert
        habit={atRisk}
        timeLeft={timeUntilMidnight(tz, now).label}
        allDone={allDone}
        onCheckIn={handleCheckIn}
        busy={atRisk !== null && pendingId === atRisk.id}
      />

      <div className="grid gap-6 lg:grid-cols-3">
        <div className="min-w-0 lg:col-span-2">
          <HabitList
            habits={habits}
            atRiskId={atRisk?.id ?? null}
            pendingId={pendingId}
            xpBursts={xpBursts}
            onCheckIn={handleCheckIn}
          />
        </div>
        <div className="min-w-0 space-y-6">
          <ChallengesCard challenges={overview.challenges} />
          {overview.coachTip && (
            <CoachCard
              tip={overview.coachTip}
              streak={habits.find((h) => h.id === overview.coachTip?.habitId)?.currentStreak ?? 0}
            />
          )}
        </div>
      </div>

      <Toast toast={toast} onDismiss={dismiss} />
    </div>
  );
}

function TodaySkeleton() {
  return (
    <div className="space-y-6" aria-busy="true" aria-label="Đang tải dữ liệu hôm nay">
      <div className="h-44 animate-pulse rounded-[20px] bg-primary-100" />
      <div className="grid grid-cols-2 gap-4 xl:grid-cols-4">
        {[0, 1, 2, 3].map((i) => (
          <div key={i} className="h-28 animate-pulse rounded-[16px] bg-white" />
        ))}
      </div>
      <div className="grid gap-6 lg:grid-cols-3">
        <div className="space-y-3 lg:col-span-2">
          {[0, 1, 2, 3].map((i) => (
            <div key={i} className="h-20 animate-pulse rounded-[16px] bg-white" />
          ))}
        </div>
        <div className="h-80 animate-pulse rounded-[16px] bg-white" />
      </div>
    </div>
  );
}
