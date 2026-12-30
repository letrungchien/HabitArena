"use client";

import { useCallback, useEffect, useState, type FormEvent } from "react";
import { Toast, useToast } from "@/components/ui/Toast";
import { ChallengeCard } from "@/features/challenges/components/ChallengeCard";
import { ChallengeForm } from "@/features/challenges/components/ChallengeForm";
import { JoinDialog } from "@/features/challenges/components/JoinDialog";
import { LoadError, PRIMARY_BUTTON } from "@/features/challenges/components/ui";
import { isClosed } from "@/features/challenges/period";
import { todayIn } from "@/features/habits/schedule";
import { detectBrowserTimezone } from "@/features/profile/timezones";
import { toApiError } from "@/lib/api";
import { getMyChallenges } from "@/services/challenge.service";
import { getAllHabits } from "@/services/habit.service";
import { getMyProfile } from "@/services/profile.service";
import type { Challenge } from "@/types/challenge";
import type { Habit } from "@/types/habit";

type Tab = "joined" | "hosted" | "closed";

const TABS: { id: Tab; label: string; empty: string; hint: string }[] = [
  {
    id: "joined",
    label: "Đang tham gia",
    empty: "Bạn chưa tham gia thử thách nào",
    hint: "Nhập mã mời bạn bè gửi cho bạn ở ô phía trên.",
  },
  {
    id: "hosted",
    label: "Tôi tổ chức",
    empty: "Bạn chưa tổ chức thử thách nào",
    hint: "Tạo một thử thách rồi gửi mã mời cho bạn bè.",
  },
  {
    id: "closed",
    label: "Đã kết thúc",
    empty: "Chưa có thử thách nào kết thúc",
    hint: "Thử thách đã kết thúc hoặc bị hủy sẽ nằm ở đây.",
  },
];

function tabOf(challenge: Challenge): Tab {
  if (isClosed(challenge)) return "closed";
  return challenge.myRole === "HOST" ? "hosted" : "joined";
}

interface PageData {
  challenges: Challenge[];
  habits: Habit[];
  timezone: string;
}

/** Màn hình Thử thách (T056): danh sách của tôi, tạo mới và tham gia bằng mã mời. */
export function ChallengesView() {
  const { toast, show, dismiss } = useToast();
  const [data, setData] = useState<PageData | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [tab, setTab] = useState<Tab>("joined");
  const [code, setCode] = useState("");
  const [dialog, setDialog] = useState<"create" | "join" | null>(null);

  const load = useCallback(async () => {
    setLoadError(null);
    try {
      const [challenges, habits, timezone] = await Promise.all([
        getMyChallenges(),
        getAllHabits(),
        // Không đọc được hồ sơ thì dùng múi giờ trình duyệt, không chặn cả trang
        getMyProfile().then(
          (p) => p.timezoneIana,
          () => detectBrowserTimezone(),
        ),
      ]);
      setData({ challenges, habits, timezone });
      // Chỉ tổ chức mà không tham gia của ai: mở sẵn tab có nội dung
      const tabs = challenges.map(tabOf);
      if (!tabs.includes("joined") && tabs.includes("hosted")) setTab("hosted");
    } catch (err) {
      setLoadError(toApiError(err).message);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  function handleAdded(challenge: Challenge, message: string) {
    setData(
      (prev) => prev && { ...prev, challenges: [challenge, ...prev.challenges.filter((c) => c.id !== challenge.id)] },
    );
    setTab(tabOf(challenge));
    setDialog(null);
    show("success", message);
  }

  if (!data) {
    if (!loadError) return <ChallengesSkeleton />;
    return (
      <LoadError title="Không tải được danh sách thử thách" message={loadError}>
        <button type="button" onClick={load} className={PRIMARY_BUTTON}>
          Thử lại
        </button>
      </LoadError>
    );
  }

  const today = todayIn(data.timezone);
  const visible = data.challenges.filter((c) => tabOf(c) === tab);
  const current = TABS.find((t) => t.id === tab)!;

  return (
    <div className="space-y-5">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h2 className="text-2xl font-extrabold tracking-tight text-slate-900 sm:text-3xl">Thử thách</h2>
          <p className="mt-1 text-slate-600">Rèn luyện cùng bạn bè để giữ động lực và nhận XP.</p>
        </div>
        <button type="button" onClick={() => setDialog("create")} className={PRIMARY_BUTTON}>
          <svg
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            strokeWidth="2.2"
            strokeLinecap="round"
            className="size-5"
            aria-hidden="true"
          >
            <path d="M12 5v14M5 12h14" />
          </svg>
          Tạo thử thách
        </button>
      </div>

      <form
        onSubmit={(e: FormEvent) => {
          e.preventDefault();
          setDialog("join");
        }}
        className="flex flex-col gap-3 rounded-[16px] border border-slate-200/80 bg-white p-4 shadow-sm sm:flex-row"
      >
        <input
          aria-label="Mã mời"
          placeholder="Nhập mã mời (VD: K7QM-X2PD)"
          value={code}
          onChange={(e) => setCode(e.target.value.toUpperCase())}
          maxLength={32}
          autoComplete="off"
          className="w-full min-w-0 flex-1 rounded-[12px] border border-slate-300 bg-white px-4 py-3 text-base outline-none placeholder:text-slate-400 focus:border-primary-600 focus:ring-4 focus:ring-primary-100 sm:text-[15px]"
        />
        <button type="submit" className={PRIMARY_BUTTON}>
          Tham gia
        </button>
      </form>

      <div role="group" aria-label="Lọc thử thách" className="flex flex-wrap gap-2">
        {TABS.map(({ id, label }) => (
          <button
            key={id}
            type="button"
            aria-pressed={tab === id}
            onClick={() => setTab(id)}
            className={`rounded-[12px] px-4 py-2.5 text-sm font-semibold whitespace-nowrap transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary-600 ${
              tab === id ? "bg-primary-600 text-white" : "bg-white text-slate-700 hover:bg-slate-100"
            }`}
          >
            {label} ({data.challenges.filter((c) => tabOf(c) === id).length})
          </button>
        ))}
      </div>

      {visible.length === 0 ? (
        <div className="rounded-[16px] border border-dashed border-slate-300 bg-white p-8 text-center sm:p-12">
          <p className="text-lg font-semibold text-slate-900">{current.empty}</p>
          <p className="mt-1 text-slate-600">{current.hint}</p>
        </div>
      ) : (
        <ul className="grid gap-4 lg:grid-cols-2">
          {visible.map((challenge) => (
            <li key={challenge.id} className="min-w-0">
              <ChallengeCard challenge={challenge} today={today} />
            </li>
          ))}
        </ul>
      )}

      {dialog === "create" && (
        <ChallengeForm
          challenge={null}
          habits={data.habits}
          today={today}
          onClose={() => setDialog(null)}
          onSaved={(c) => handleAdded(c, `Đã tạo thử thách “${c.title}”. Mã mời: ${c.inviteCode}`)}
        />
      )}
      {dialog === "join" && (
        <JoinDialog
          initialCode={code}
          habits={data.habits}
          onClose={() => setDialog(null)}
          onJoined={(c) => {
            setCode("");
            handleAdded(c, `Bạn đã tham gia “${c.title}”.`);
          }}
        />
      )}

      <Toast toast={toast} onDismiss={dismiss} />
    </div>
  );
}

function ChallengesSkeleton() {
  return (
    <div className="space-y-5" aria-busy="true" aria-label="Đang tải danh sách thử thách">
      <div className="h-16 w-72 max-w-full animate-pulse rounded-[16px] bg-white" />
      <div className="h-20 animate-pulse rounded-[16px] bg-white" />
      <div className="grid gap-4 lg:grid-cols-2">
        {[0, 1].map((i) => (
          <div key={i} className="h-56 animate-pulse rounded-[16px] bg-white" />
        ))}
      </div>
    </div>
  );
}
