"use client";

import { useSearchParams } from "next/navigation";
import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { Toast, useToast } from "@/components/ui/Toast";
import { useAuth } from "@/features/auth/AuthProvider";
import { ProgressDialog } from "@/features/habits/components/ProgressDialog";
import { RestoreStreakDialog } from "@/features/habits/components/RestoreStreakDialog";
import { todayIn } from "@/features/habits/schedule";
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
import { checkInToday } from "@/services/check-in.service";
import { getMyProfile } from "@/services/profile.service";
import { getTodayOverview } from "@/services/today.service";
import type { TodayHabit, TodayOverview } from "@/types/today";

/**
 * Màn hình Hôm nay (T031): lời chào theo giờ địa phương, tiến độ ngày, cảnh báo sắp mất chuỗi,
 * danh sách thói quen đến lịch với check-in 1 chạm, thử thách đang tham gia và gợi ý AI Coach.
 *
 * Thói quen, chuỗi và tỷ lệ hoàn thành là dữ liệu thật; phần còn mẫu xem today.service.ts.
 */
export function TodayView() {
  const { user } = useAuth();
  const now = useNow();
  const focusId = Number(useSearchParams().get("habit")) || null;
  const { toast, show, dismiss } = useToast();

  const [overview, setOverview] = useState<TodayOverview | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [timezone, setTimezone] = useState<string | null>(null);
  const [profileName, setProfileName] = useState<string | null>(null);
  const [pendingId, setPendingId] = useState<number | null>(null);
  const [streakBursts, setStreakBursts] = useState<Record<number, number>>({});
  const [progressOf, setProgressOf] = useState<TodayHabit | null>(null);
  const [restoreOf, setRestoreOf] = useState<TodayHabit | null>(null);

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

  // Qua nửa đêm khi trang vẫn mở: danh sách và check-in là của ngày hôm trước, phải tải lại
  const today = todayIn(tz);
  const shownDay = useRef<{ tz: string; today: string } | null>(null);
  useEffect(() => {
    const previous = shownDay.current;
    shownDay.current = { tz, today };
    if (previous && previous.tz === tz && previous.today !== today) {
      setStreakBursts({});
      void load();
    }
  }, [tz, today, load]);

  // Mở từ cảnh báo sắp mất chuỗi: cuộn tới đúng thói quen khi danh sách đã hiện
  const loaded = overview !== null;
  useEffect(() => {
    if (loaded && focusId) document.getElementById(`habit-${focusId}`)?.scrollIntoView({ block: "center" });
  }, [loaded, focusId]);

  const habits = useMemo(() => overview?.habits ?? [], [overview]);
  const doneCount = habits.filter((h) => h.checkedInToday).length;
  const allDone = habits.length > 0 && habits.every((h) => h.completedToday);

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
        const result = await checkInToday(habit.id);
        setOverview(
          (prev) =>
            prev && {
              ...prev,
              habits: prev.habits.map((h) =>
                h.id === habit.id
                  ? {
                      ...h,
                      checkedInToday: true,
                      completedToday: result.completed,
                      currentValue: result.achievedValue,
                      currentStreak: result.currentStreak,
                      // Tính lại ở server, có ngay sau lần tải lại bên dưới
                      restorableStreak: 0,
                    }
                  : h,
              ),
            },
        );
        setStreakBursts((prev) => ({ ...prev, [habit.id]: result.currentStreak }));
        show("success", `Đã check-in “${habit.title}” · chuỗi ${result.currentStreak} ngày 🔥`);
        // Cập nhật các thẻ số liệu; lỗi thì giữ số cũ vì check-in đã thành công
        getTodayOverview().then(setOverview, () => undefined);
      } catch (err) {
        const error = toApiError(err);
        show("error", error.message);
        // Đã check-in ở nơi khác, đổi lịch hoặc tạm dừng: tải lại cho khớp server
        if (["CHECKIN_ALREADY_EXISTS", "HABIT_NOT_DUE_TODAY", "HABIT_NOT_ACTIVE"].includes(error.code)) void load();
      } finally {
        setPendingId(null);
      }
    },
    [pendingId, show, load],
  );

  if (loadError && !overview) {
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

      <StatCards stats={overview.stats} xp={overview.xp} doneCount={doneCount} totalCount={habits.length} />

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
            focusId={focusId}
            pendingId={pendingId}
            streakBursts={streakBursts}
            onCheckIn={handleCheckIn}
            onShowProgress={setProgressOf}
            onRestoreStreak={setRestoreOf}
          />
        </div>
        <div className="min-w-0 space-y-6">
          <ChallengesCard challenges={overview.challenges} />
          {overview.coachTip && <CoachCard tip={overview.coachTip} />}
        </div>
      </div>

      {progressOf && <ProgressDialog habit={progressOf} onClose={() => setProgressOf(null)} />}
      {restoreOf && (
        <RestoreStreakDialog
          habit={restoreOf}
          onClose={() => setRestoreOf(null)}
          onRestored={(saved) => {
            setRestoreOf(null);
            show("success", `Đã khôi phục chuỗi ${saved.currentStreak} ngày của “${saved.title}”.`);
            void load();
          }}
        />
      )}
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
