"use client";

import Link from "next/link";
import { useCallback, useEffect, useRef, useState } from "react";
import { Toast, useToast } from "@/components/ui/Toast";
import { LoadError, PRIMARY_BUTTON } from "@/features/challenges/components/ui";
import { HistoryCard } from "@/features/coach/components/HistoryCard";
import { ProposalCard, type ProposalAction } from "@/features/coach/components/ProposalCard";
import { WeekAnalysisCard } from "@/features/coach/components/WeekAnalysisCard";
import { detectBrowserTimezone } from "@/features/profile/timezones";
import { TodayIcon } from "@/features/today/components/TodayIcons";
import { toApiError, type ApiError } from "@/lib/api";
import { getHabitProgress } from "@/services/check-in.service";
import {
  analyzeHabit,
  confirmRecommendation,
  getLatestRecommendation,
  getRecommendations,
  RECOMMENDATION_PAGE_SIZE,
  rejectRecommendation,
} from "@/services/coach.service";
import { getAllHabits } from "@/services/habit.service";
import { getMyProfile } from "@/services/profile.service";
import type { HabitProgress } from "@/types/check-in";
import type { Recommendation } from "@/types/coach";
import type { Habit } from "@/types/habit";

interface PageData {
  habits: Habit[];
  timezone: string;
  history: Recommendation[];
  hasMore: boolean;
}

interface HabitDetail {
  habitId: number;
  progress: HabitProgress;
  latest: Recommendation | null;
}

/** Thử lại ngay cũng cho kết quả y hệt nên không hiện nút "Thử lại". */
const NO_RETRY = ["INSUFFICIENT_HISTORY", "AI_DAILY_LIMIT_REACHED", "HABIT_NOT_ACTIVE"];
/** Dữ liệu trên màn hình đã khác server, cần tải lại. */
const STALE = ["RECOMMENDATION_OUTDATED", "RECOMMENDATION_ALREADY_RESOLVED", "HABIT_ARCHIVED", "HABIT_NOT_ACTIVE"];

/** Màn hình AI Coach (T067, US-10): phân tích 7 ngày, xem đề xuất rồi xác nhận hoặc từ chối. */
export function CoachView() {
  const { toast, show, dismiss } = useToast();
  const [data, setData] = useState<PageData | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [detail, setDetail] = useState<HabitDetail | null>(null);
  const [detailError, setDetailError] = useState<string | null>(null);
  const [busy, setBusy] = useState<ProposalAction | null>(null);
  const [analyzeError, setAnalyzeError] = useState<ApiError | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);
  const [loadingMore, setLoadingMore] = useState(false);
  const lastDetail = useRef(0);

  const load = useCallback(async () => {
    setLoadError(null);
    try {
      const [habits, timezone, page] = await Promise.all([
        getAllHabits(),
        // Không đọc được hồ sơ thì dùng múi giờ trình duyệt, không chặn cả trang
        getMyProfile().then(
          (p) => p.timezoneIana,
          () => detectBrowserTimezone(),
        ),
        getRecommendations(0),
      ]);
      const active = habits.filter((h) => h.status === "ACTIVE");
      // Lần đầu: mở thói quen đang có đề xuất chờ xác nhận, không có thì thói quen đầu tiên
      const waiting = page.items.find((r) => r.status === "PENDING_CONFIRMATION")?.habitId;
      setData({ habits, timezone, history: page.items, hasMore: page.hasMore });
      setSelectedId((prev) => (active.find((h) => h.id === prev) ?? active.find((h) => h.id === waiting) ?? active[0])?.id ?? null);
    } catch (err) {
      setLoadError(toApiError(err).message);
    }
  }, []);

  const loadDetail = useCallback(async (habitId: number) => {
    const request = ++lastDetail.current;
    setDetailError(null);
    try {
      const [progress, latest] = await Promise.all([getHabitProgress(habitId, 7), getLatestRecommendation(habitId)]);
      if (request === lastDetail.current) setDetail({ habitId, progress, latest });
    } catch (err) {
      if (request === lastDetail.current) setDetailError(toApiError(err).message);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  useEffect(() => {
    if (selectedId !== null) void loadDetail(selectedId);
  }, [selectedId, loadDetail]);

  function selectHabit(id: number) {
    setSelectedId(id);
    setAnalyzeError(null);
    setActionError(null);
  }

  /** Ghi đề xuất vừa đổi vào thẻ đề xuất và lịch sử. */
  function store(item: Recommendation, habit?: Habit) {
    setDetail((prev) => prev && { ...prev, latest: item });
    setData((prev) => {
      if (!prev) return prev;
      const known = prev.history.some((r) => r.id === item.id);
      return {
        ...prev,
        history: known ? prev.history.map((r) => (r.id === item.id ? item : r)) : [item, ...prev.history],
        habits: habit ? prev.habits.map((h) => (h.id === habit.id ? habit : h)) : prev.habits,
      };
    });
  }

  async function analyze(habitId: number) {
    setBusy("analyze");
    setAnalyzeError(null);
    setActionError(null);
    try {
      store(await analyzeHabit(habitId));
    } catch (err) {
      const error = toApiError(err);
      setAnalyzeError(error);
      if (STALE.includes(error.code)) void load();
    } finally {
      setBusy(null);
    }
  }

  async function resolve(action: "confirm" | "reject", item: Recommendation) {
    setBusy(action);
    setActionError(null);
    try {
      if (action === "confirm") {
        const { recommendation, habit } = await confirmRecommendation(item.id);
        store(recommendation, habit);
        show("success", `Đã cập nhật mục tiêu cho “${habit.title}”.`);
        // Lịch đổi thì ngày đến lịch trong biểu đồ cũng đổi
        void loadDetail(habit.id);
      } else {
        store(await rejectRecommendation(item.id));
        show("success", "Đã từ chối đề xuất. Thói quen được giữ nguyên.");
      }
    } catch (err) {
      const error = toApiError(err);
      setActionError(error.message);
      if (STALE.includes(error.code)) {
        show("error", error.message);
        void load();
        void loadDetail(item.habitId);
      }
    } finally {
      setBusy(null);
    }
  }

  async function loadMore() {
    if (!data) return;
    setLoadingMore(true);
    try {
      // Vừa phân tích thêm thì trang trên server đã dịch xuống, nên tính trang theo số dòng rồi bỏ dòng trùng
      const page = await getRecommendations(Math.floor(data.history.length / RECOMMENDATION_PAGE_SIZE));
      setData(
        (prev) =>
          prev && {
            ...prev,
            history: [...prev.history, ...page.items.filter((r) => !prev.history.some((p) => p.id === r.id))],
            hasMore: page.hasMore,
          },
      );
    } catch (err) {
      show("error", toApiError(err).message);
    } finally {
      setLoadingMore(false);
    }
  }

  if (!data) {
    if (!loadError) return <CoachSkeleton />;
    return (
      <LoadError title="Không tải được AI Coach" message={loadError}>
        <button type="button" onClick={load} className={PRIMARY_BUTTON}>
          Thử lại
        </button>
      </LoadError>
    );
  }

  const active = data.habits.filter((h) => h.status === "ACTIVE");
  const habit = active.find((h) => h.id === selectedId) ?? null;
  const shown = habit && detail?.habitId === habit.id ? detail : null;

  return (
    <div className="space-y-5">
      <section className="flex flex-col gap-4 rounded-[16px] border border-slate-200/80 bg-white p-5 shadow-sm sm:p-6 lg:flex-row lg:items-center lg:justify-between">
        <div className="flex items-center gap-4">
          <span className="inline-flex size-14 shrink-0 items-center justify-center rounded-[14px] bg-primary-600 text-white">
            <TodayIcon name="robot" className="size-7" />
          </span>
          <div>
            <h2 className="text-xl font-extrabold tracking-tight text-slate-900 sm:text-2xl">AI Habit Coach</h2>
            <p className="mt-0.5 text-slate-600">Gợi ý mục tiêu vừa sức từ kết quả thật của bạn.</p>
          </div>
        </div>
        {habit && (
          <div className="flex flex-col gap-3 sm:flex-row">
            <select
              aria-label="Thói quen cần phân tích"
              value={habit.id}
              onChange={(e) => selectHabit(Number(e.target.value))}
              disabled={busy !== null}
              className="w-full min-w-0 rounded-[12px] border border-slate-300 bg-white px-4 py-3 text-base font-medium text-slate-900 outline-none focus:border-primary-600 focus:ring-4 focus:ring-primary-100 disabled:bg-slate-50 sm:w-56 sm:text-[15px]"
            >
              {active.map((h) => (
                <option key={h.id} value={h.id}>
                  {h.title}
                </option>
              ))}
            </select>
            <button
              type="button"
              onClick={() => void analyze(habit.id)}
              disabled={busy !== null || !shown}
              className={PRIMARY_BUTTON}
            >
              <TodayIcon name="sparkle" className="size-5" />
              {busy === "analyze" ? "Đang phân tích..." : "Phân tích 7 ngày"}
            </button>
          </div>
        )}
      </section>

      {habit && analyzeError && (
        <section
          role="alert"
          className="flex flex-col gap-4 rounded-[16px] border border-orange-200 bg-orange-50 p-5 sm:flex-row sm:items-center"
        >
          <span className="inline-flex size-11 shrink-0 items-center justify-center rounded-[12px] bg-orange-100 text-orange-700">
            <TodayIcon name="alert" className="size-6" />
          </span>
          <p className="flex-1 text-orange-950">
            {analyzeError.message} Bạn vẫn theo dõi thói quen bình thường.
          </p>
          {!NO_RETRY.includes(analyzeError.code) && (
            <button
              type="button"
              onClick={() => void analyze(habit.id)}
              disabled={busy !== null}
              className="shrink-0 rounded-[12px] border border-orange-300 bg-white px-5 py-2.5 font-semibold text-orange-800 hover:bg-orange-100 disabled:opacity-60"
            >
              Thử lại
            </button>
          )}
        </section>
      )}

      <div className="grid items-start gap-5 lg:grid-cols-2 xl:grid-cols-3">
        {!habit ? (
          <div className="rounded-[16px] border border-dashed border-slate-300 bg-white p-8 text-center sm:p-12 xl:col-span-2">
            <p className="text-lg font-semibold text-slate-900">Bạn chưa có thói quen nào đang hoạt động</p>
            <p className="mt-1 text-slate-600">AI cần ít nhất vài ngày check-in để đưa ra gợi ý.</p>
            <Link href="/habits/new" className={`${PRIMARY_BUTTON} mt-5`}>
              Tạo thói quen
            </Link>
          </div>
        ) : shown ? (
          <>
            <WeekAnalysisCard habit={habit} progress={shown.progress} />
            <ProposalCard
              habit={habit}
              proposal={shown.latest}
              busy={busy}
              error={actionError}
              onConfirm={() => shown.latest && void resolve("confirm", shown.latest)}
              onReject={() => shown.latest && void resolve("reject", shown.latest)}
            />
          </>
        ) : detailError ? (
          <div className="xl:col-span-2">
            <LoadError title="Không tải được kết quả của thói quen" message={detailError}>
              <button type="button" onClick={() => void loadDetail(habit.id)} className={PRIMARY_BUTTON}>
                Thử lại
              </button>
            </LoadError>
          </div>
        ) : (
          <>
            <div className="h-96 animate-pulse rounded-[16px] bg-white" aria-busy="true" aria-label="Đang tải" />
            <div className="h-96 animate-pulse rounded-[16px] bg-white" />
          </>
        )}
        <HistoryCard
          items={data.history}
          habits={data.habits}
          timezone={data.timezone}
          hasMore={data.hasMore}
          loadingMore={loadingMore}
          onLoadMore={() => void loadMore()}
        />
      </div>

      <Toast toast={toast} onDismiss={dismiss} />
    </div>
  );
}

function CoachSkeleton() {
  return (
    <div className="space-y-5" aria-busy="true" aria-label="Đang tải AI Coach">
      <div className="h-28 animate-pulse rounded-[16px] bg-white" />
      <div className="grid gap-5 lg:grid-cols-2 xl:grid-cols-3">
        {[0, 1, 2].map((i) => (
          <div key={i} className="h-96 animate-pulse rounded-[16px] bg-white" />
        ))}
      </div>
    </div>
  );
}
