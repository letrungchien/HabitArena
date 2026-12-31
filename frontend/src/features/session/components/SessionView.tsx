"use client";

import Link from "next/link";
import { useCallback, useEffect, useRef, useState } from "react";
import { Dialog } from "@/components/ui/Dialog";
import { Toast, useToast } from "@/components/ui/Toast";
import { lookOf } from "@/features/habits/look";
import { formatDate } from "@/features/habits/schedule";
import { detectBrowserTimezone } from "@/features/profile/timezones";
import { FinishDialog } from "@/features/session/components/FinishDialog";
import { SessionTimer } from "@/features/session/components/SessionTimer";
import { formatClock, timeIn, unitSeconds } from "@/features/session/duration";
import { receive, useElapsed, type ReceivedSession } from "@/features/session/useSessionClock";
import { TONE_TILE, TodayIcon } from "@/features/today/components/TodayIcons";
import { ApiError, toApiError } from "@/lib/api";
import { getRecentCheckIns } from "@/services/check-in.service";
import { getAllHabits } from "@/services/habit.service";
import { getMyProfile } from "@/services/profile.service";
import {
  cancelSession,
  finishSession,
  getActiveSession,
  pauseSession,
  resumeSession,
  startSession,
} from "@/services/session.service";
import type { CheckIn } from "@/types/check-in";
import type { Habit } from "@/types/habit";
import type { FinishSessionRequest, FinishSessionResult, Session } from "@/types/session";

interface PageData {
  habit: Habit;
  /** Thói quen khác cũng đang có phiên mở */
  otherActive: Habit | null;
  recent: CheckIn[];
  timezone: string;
}

/** Trạng thái trên máy đã cũ (tab khác, job đóng phiên): phải tải lại từ server. */
const STALE_CODES = ["SESSION_CONFLICT", "SESSION_EXPIRED", "INVALID_STATE_TRANSITION", "HABIT_NOT_ACTIVE"];

/**
 * Phiên tập trung (T040, US-05.1 → US-05.5). Đồng hồ luôn dựng lại từ dữ liệu server nên tải lại trang,
 * đổi tab hay máy ngủ dậy vẫn đúng giờ.
 */
export function SessionView({ habitId }: { habitId: number }) {
  const { toast, show, dismiss } = useToast();
  const [data, setData] = useState<PageData | null>(null);
  const [active, setActive] = useState<ReceivedSession | null>(null);
  const [result, setResult] = useState<FinishSessionResult | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [dialog, setDialog] = useState<"finish" | "cancel" | null>(null);
  /** Tăng sau mỗi thao tác: kết quả đồng bộ gửi trước đó đã cũ thì bỏ qua */
  const version = useRef(0);
  const elapsed = useElapsed(active);

  const load = useCallback(async () => {
    const startedAt = ++version.current;
    setLoadError(null);
    try {
      const [habits, session, recent, timezone] = await Promise.all([
        getAllHabits(),
        getActiveSession(habitId),
        // Phần phụ: lỗi thì để trống, không chặn đồng hồ
        getRecentCheckIns(habitId, 5).catch(() => []),
        getMyProfile().then(
          (p) => p.timezoneIana,
          () => detectBrowserTimezone(),
        ),
      ]);
      if (startedAt !== version.current) return;
      const habit = habits.find((h) => h.id === habitId);
      if (!habit) throw new ApiError("Không tìm thấy thói quen này.", "RESOURCE_NOT_FOUND", 404);
      const otherActive = habits.find((h) => h.id !== habitId && h.activeSessionId !== null) ?? null;
      setData({ habit, otherActive, recent, timezone });
      setActive(session && receive(session));
    } catch (err) {
      if (startedAt === version.current) setLoadError(toApiError(err).message);
    }
  }, [habitId]);

  useEffect(() => {
    void load();
  }, [load]);

  // Quay lại tab: bộ đếm trình duyệt có thể đã dừng, hoặc phiên đã đổi ở nơi khác
  useEffect(() => {
    async function sync() {
      if (document.visibilityState !== "visible") return;
      const startedAt = version.current;
      try {
        const session = await getActiveSession(habitId);
        if (startedAt === version.current) setActive(session && receive(session));
      } catch {
        // Mất mạng tạm thời: giữ đồng hồ đang chạy
      }
    }
    document.addEventListener("visibilitychange", sync);
    return () => document.removeEventListener("visibilitychange", sync);
  }, [habitId]);

  // Quá 4 giờ thì server đóng phiên: hỏi lại server thay vì đếm tiếp
  const expiresAt = active?.session.expiresAt;
  const serverTime = active?.session.serverTimeUtc;
  useEffect(() => {
    if (!expiresAt || !serverTime) return;
    const left = Date.parse(expiresAt) - Date.parse(serverTime) + 1500;
    const id = setTimeout(() => {
      setDialog(null);
      show("error", "Phiên đã quá thời lượng tối đa nên được đóng lại.");
      void load();
    }, Math.max(0, left));
    return () => clearTimeout(id);
  }, [expiresAt, serverTime, load, show]);

  async function run(action: () => Promise<void>) {
    if (busy) return;
    setBusy(true);
    version.current++;
    try {
      await action();
    } catch (err) {
      const error = toApiError(err);
      show("error", error.message);
      if (STALE_CODES.includes(error.code)) await load();
    } finally {
      setBusy(false);
      setDialog(null);
    }
  }

  const change = (request: () => Promise<Session>) =>
    run(async () => {
      setActive(receive(await request()));
      setResult(null);
    });

  const finish = (sessionId: number, request: FinishSessionRequest) =>
    run(async () => {
      const finished = await finishSession(sessionId, request);
      setActive(null);
      setResult(finished);
      await load();
    });

  const cancel = (sessionId: number) =>
    run(async () => {
      await cancelSession(sessionId);
      setActive(null);
      show("success", "Đã hủy phiên, thời gian không được ghi nhận.");
    });

  if (loadError && !data) {
    return (
      <section className="rounded-[var(--radius-card)] border border-red-200 bg-white p-8 text-center">
        <p className="text-lg font-semibold text-slate-900">Không mở được phiên tập trung</p>
        <p className="mt-2 text-slate-600">{loadError}</p>
        <div className="mt-5 flex justify-center gap-3">
          <Link href="/habits" className="rounded-[12px] border border-slate-300 px-5 py-3 font-semibold text-slate-700 hover:bg-slate-50">
            Về Thói quen
          </Link>
          <button
            type="button"
            onClick={load}
            className="rounded-[12px] bg-primary-600 px-5 py-3 font-semibold text-white hover:bg-primary-700"
          >
            Thử lại
          </button>
        </div>
      </section>
    );
  }

  if (!data) return <SessionSkeleton />;

  const { habit, otherActive, recent, timezone } = data;
  const session = active?.session ?? null;
  const paused = session?.status === "PAUSED";
  const perUnit = unitSeconds(habit.unit);
  const look = lookOf(habit.category);

  return (
    <div className="space-y-5">
      {otherActive && (
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-[16px] border border-orange-200 bg-orange-50 px-5 py-4">
          <p className="font-medium text-orange-900">“{otherActive.title}” cũng đang có một phiên chưa kết thúc</p>
          <Link href={`/habits/${otherActive.id}/session`} className="font-semibold text-orange-800 hover:underline">
            Xem phiên
          </Link>
        </div>
      )}

      <nav aria-label="Đường dẫn" className="text-slate-600">
        <Link href="/today" className="hover:text-primary-700 hover:underline">
          Hôm nay
        </Link>
        <span className="mx-2" aria-hidden="true">
          /
        </span>
        <span className="font-semibold text-slate-900">{habit.title}</span>
      </nav>

      <div className="grid gap-6 lg:grid-cols-3">
        <section className="min-w-0 rounded-[20px] border border-slate-200/80 bg-white p-5 shadow-sm sm:p-8 lg:col-span-2">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="flex min-w-0 items-center gap-3">
              <span className={`inline-flex size-12 shrink-0 items-center justify-center rounded-[14px] ${TONE_TILE[look.tone]}`}>
                <TodayIcon name={look.icon} className="size-6" />
              </span>
              <h2 className="min-w-0 text-lg font-bold break-words text-slate-900 sm:text-xl">
                {habit.title} · Mục tiêu {habit.targetValue} {habit.unit}
              </h2>
            </div>
            {session && (
              <span
                role="status"
                className={`inline-flex items-center gap-2 rounded-full px-3 py-1 text-sm font-semibold ${
                  paused ? "bg-amber-100 text-amber-800" : "bg-emerald-100 text-emerald-800"
                }`}
              >
                <span aria-hidden="true" className={`size-2 rounded-full ${paused ? "bg-amber-500" : "bg-emerald-600"}`} />
                {paused ? "Tạm dừng" : "Đang chạy"}
              </span>
            )}
          </div>

          <div className="py-8">
            {result && !session ? (
              <FinishedPanel result={result} habit={habit} />
            ) : (
              <SessionTimer
                elapsedSec={elapsed}
                targetSec={perUnit === null ? null : perUnit * habit.targetValue}
                paused={paused}
              />
            )}
          </div>

          <div className="mx-auto flex max-w-md flex-col gap-3 sm:flex-row">
            {session ? (
              <>
                <button
                  type="button"
                  disabled={busy}
                  onClick={() => change(() => (paused ? resumeSession(session.id) : pauseSession(session.id)))}
                  className="flex-1 rounded-[12px] border border-slate-300 bg-white px-5 py-3.5 font-semibold text-slate-900 hover:bg-slate-50 disabled:opacity-60"
                >
                  {paused ? "Tiếp tục" : "Tạm dừng"}
                </button>
                <button
                  type="button"
                  disabled={busy}
                  onClick={() => setDialog("finish")}
                  className="flex-1 rounded-[12px] bg-primary-600 px-5 py-3.5 font-semibold text-white hover:bg-primary-700 disabled:opacity-60"
                >
                  Kết thúc
                </button>
              </>
            ) : (
              <>
                {result && (
                  <Link
                    href="/today"
                    className="flex-1 rounded-[12px] border border-slate-300 bg-white px-5 py-3.5 text-center font-semibold text-slate-900 hover:bg-slate-50"
                  >
                    Về Hôm nay
                  </Link>
                )}
                <button
                  type="button"
                  disabled={busy || habit.status !== "ACTIVE"}
                  onClick={() => change(() => startSession(habit.id))}
                  className="flex-1 rounded-[12px] bg-primary-600 px-5 py-3.5 font-semibold text-white hover:bg-primary-700 disabled:opacity-60"
                >
                  {busy ? "Đang mở..." : result ? "Bắt đầu phiên mới" : "Bắt đầu"}
                </button>
              </>
            )}
          </div>

          <p className="mt-5 text-center text-sm text-slate-500">
            {habit.status !== "ACTIVE"
              ? "Thói quen đang không hoạt động nên chưa thể bắt đầu phiên."
              : session
                ? "Phiên được lưu tự động, tải lại trang vẫn giữ trạng thái."
                : "Thời gian tạm dừng không được tính. Mỗi phiên dài tối đa 4 giờ."}
          </p>
          {session && (
            <p className="mt-2 text-center">
              <button
                type="button"
                disabled={busy}
                onClick={() => setDialog("cancel")}
                className="rounded-lg px-3 py-1.5 text-sm font-semibold text-slate-500 hover:text-red-600 disabled:opacity-60"
              >
                Hủy phiên
              </button>
            </p>
          )}
        </section>

        <div className="min-w-0 space-y-6">
          {session && <SessionInfo session={session} timezone={timezone} />}
          <RecentCheckIns items={recent} unit={habit.unit} />
        </div>
      </div>

      {dialog === "finish" && session && (
        <FinishDialog
          habit={habit}
          elapsedSec={elapsed}
          busy={busy}
          onClose={() => setDialog(null)}
          onConfirm={(request) => finish(session.id, request)}
        />
      )}
      {dialog === "cancel" && session && (
        <Dialog title="Hủy phiên?" size="sm" busy={busy} onClose={() => setDialog(null)}>
          <p className="px-5 py-5 text-slate-700 sm:px-7">
            {formatClock(elapsed)} vừa tập trung sẽ không được ghi nhận và không khôi phục được.
          </p>
          <div className="flex justify-end gap-3 border-t border-slate-200 bg-slate-50 px-5 py-4 sm:px-7">
            <button
              type="button"
              data-autofocus
              disabled={busy}
              onClick={() => setDialog(null)}
              className="rounded-[12px] border border-slate-300 bg-white px-5 py-2.5 font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-60"
            >
              Giữ phiên
            </button>
            <button
              type="button"
              disabled={busy}
              onClick={() => cancel(session.id)}
              className="rounded-[12px] bg-red-600 px-5 py-2.5 font-semibold text-white hover:bg-red-700 disabled:opacity-60"
            >
              {busy ? "Đang hủy..." : "Hủy phiên"}
            </button>
          </div>
        </Dialog>
      )}
      <Toast toast={toast} onDismiss={dismiss} />
    </div>
  );
}

function FinishedPanel({ result, habit }: { result: FinishSessionResult; habit: Habit }) {
  const { checkIn, checkInSkippedReason } = result;
  return (
    <div role="status" className="mx-auto max-w-md text-center">
      <p className="font-semibold text-emerald-700">Đã hoàn thành phiên</p>
      <p className="mt-2 text-5xl font-extrabold text-slate-900 tabular-nums sm:text-6xl">
        {formatClock(result.session.elapsedSec)}
      </p>
      {checkIn && (
        <p className="mt-4 text-slate-700">
          Đã check-in {checkIn.achievedValue}/{habit.targetValue} {habit.unit}.{" "}
          {checkIn.completed
            ? `Chuỗi hiện tại: ${checkIn.currentStreak} ngày 🔥`
            : "Chưa đạt mục tiêu nên hôm nay không tính vào chuỗi."}
        </p>
      )}
      {checkInSkippedReason && (
        <p className="mt-4 text-amber-800">
          {checkInSkippedReason === "CHECKIN_ALREADY_EXISTS"
            ? "Hôm nay đã check-in trước đó nên không ghi thêm check-in."
            : "Hôm nay không có trong lịch của thói quen nên không check-in."}
        </p>
      )}
    </div>
  );
}

function SessionInfo({ session, timezone }: { session: Session; timezone: string }) {
  // Tính tại lúc server trả lời: tổng thời gian trôi qua trừ thời gian tập trung
  const wallSec = Math.round((Date.parse(session.serverTimeUtc) - Date.parse(session.startedAt)) / 1000);
  const pausedSec = Math.max(0, wallSec - session.elapsedSec);
  return (
    <section className="rounded-[16px] border border-slate-200/80 bg-white p-5 shadow-sm sm:p-6">
      <h2 className="text-lg font-bold text-slate-900">Thông tin phiên</h2>
      <dl className="mt-4 space-y-3 text-[15px]">
        <InfoRow label="Bắt đầu lúc" value={timeIn(timezone, session.startedAt)} />
        {session.status === "RUNNING" && pausedSec > 0 && (
          <InfoRow label="Đã tạm dừng" value={formatClock(pausedSec)} />
        )}
        <InfoRow label="Tự đóng lúc" value={timeIn(timezone, session.expiresAt)} />
      </dl>
    </section>
  );
}

function InfoRow({ label, value }: { label: string; value: string }) {
  return (
    <div className="flex justify-between gap-3">
      <dt className="text-slate-600">{label}</dt>
      <dd className="font-semibold text-slate-900 tabular-nums">{value}</dd>
    </div>
  );
}

function RecentCheckIns({ items, unit }: { items: CheckIn[]; unit: string }) {
  return (
    <section className="rounded-[16px] border border-slate-200/80 bg-white p-5 shadow-sm sm:p-6">
      <h2 className="text-lg font-bold text-slate-900">Check-in gần đây</h2>
      {items.length === 0 ? (
        <p className="mt-3 text-sm text-slate-600">Chưa có check-in nào trong 30 ngày qua.</p>
      ) : (
        <ul className="mt-4 space-y-3">
          {items.map((item) => (
            <li key={item.id} className="flex items-center justify-between gap-3 rounded-[12px] bg-primary-50/60 px-4 py-3">
              <span>
                <span className="block font-semibold text-slate-900">{formatDate(item.localDate)}</span>
                <span className="text-sm text-slate-600">
                  {item.achievedValue} {unit}
                </span>
              </span>
              <span className={`text-sm font-semibold ${item.completed ? "text-emerald-700" : "text-amber-700"}`}>
                {item.completed ? "✓ Đạt" : "Chưa đạt"}
              </span>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}

function SessionSkeleton() {
  return (
    <div className="grid gap-6 lg:grid-cols-3" aria-busy="true" aria-label="Đang tải phiên tập trung">
      <div className="h-[32rem] animate-pulse rounded-[20px] bg-white lg:col-span-2" />
      <div className="h-64 animate-pulse rounded-[16px] bg-white" />
    </div>
  );
}
