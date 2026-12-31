"use client";

import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { useCallback, useEffect, useState } from "react";
import { useAuth } from "@/features/auth/AuthProvider";
import { LoadError, PRIMARY_BUTTON, StatusBadge } from "@/features/challenges/components/ui";
import { formatPeriod } from "@/features/challenges/period";
import { ActivityFeed } from "@/features/leaderboard/components/ActivityFeed";
import { MyRankCard } from "@/features/leaderboard/components/MyRankCard";
import { Podium } from "@/features/leaderboard/components/Podium";
import { RankingList } from "@/features/leaderboard/components/RankingList";
import { useLeaderboard } from "@/features/leaderboard/useLeaderboard";
import { useRealtimeStatus } from "@/hooks/useRealtimeStatus";
import { toApiError } from "@/lib/api";
import { getMyChallenges } from "@/services/challenge.service";
import type { Challenge } from "@/types/challenge";

const PODIUM_SIZE = 3;

/** Thử thách mở sẵn khi địa chỉ không ghi rõ: đang diễn ra, rồi tới vừa kết thúc. */
function defaultChallenge(challenges: Challenge[]): Challenge | undefined {
  return (
    challenges.find((c) => c.status === "ACTIVE") ?? challenges.find((c) => c.status === "COMPLETED") ?? challenges[0]
  );
}

/** Màn hình Bảng xếp hạng (T061): chọn thử thách, thứ hạng và hoạt động tự cập nhật. */
export function LeaderboardView() {
  const router = useRouter();
  const requested = useSearchParams().get("challenge");
  const [challenges, setChallenges] = useState<Challenge[] | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoadError(null);
    try {
      setChallenges(await getMyChallenges());
    } catch (err) {
      setLoadError(toApiError(err).message);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  // Server từ chối kênh nghĩa là đã rời thử thách ở nơi khác: đọc lại danh sách để trang phản ánh đúng
  const handleDenied = useCallback(() => void load(), [load]);

  if (!challenges) {
    if (!loadError) return <LeaderboardSkeleton />;
    return (
      <LoadError title="Không tải được bảng xếp hạng" message={loadError}>
        <button type="button" onClick={load} className={PRIMARY_BUTTON}>
          Thử lại
        </button>
      </LoadError>
    );
  }

  if (challenges.length === 0) {
    return (
      <div className="rounded-[16px] border border-dashed border-slate-300 bg-white p-8 text-center sm:p-12">
        <p className="text-lg font-semibold text-slate-900">Bạn chưa tham gia thử thách nào</p>
        <p className="mt-1 text-slate-600">Bảng xếp hạng so XP giữa các thành viên trong cùng một thử thách.</p>
        <Link href="/challenges" className={`${PRIMARY_BUTTON} mt-5`}>
          Đến trang Thử thách
        </Link>
      </div>
    );
  }

  const selected = requested ? challenges.find((c) => String(c.id) === requested) : defaultChallenge(challenges);

  return (
    <div className="space-y-5">
      <div className="flex flex-col gap-2 rounded-[16px] border border-slate-200/80 bg-white p-4 shadow-sm sm:p-5">
        <label htmlFor="leaderboard-challenge" className="text-sm font-semibold text-slate-900">
          Thử thách
        </label>
        <select
          id="leaderboard-challenge"
          value={selected?.id ?? ""}
          onChange={(e) => router.replace(`/leaderboard?challenge=${e.target.value}`, { scroll: false })}
          className="w-full min-w-0 rounded-[12px] border border-slate-300 bg-white px-4 py-3 text-base outline-none focus:border-primary-600 focus:ring-4 focus:ring-primary-100 sm:max-w-xl sm:text-[15px]"
        >
          {!selected && <option value="">Chọn thử thách</option>}
          {challenges.map((c) => (
            <option key={c.id} value={c.id}>
              {c.title}
            </option>
          ))}
        </select>
        {selected && (
          <div className="flex flex-wrap items-center gap-x-3 gap-y-2 text-sm text-slate-600">
            <StatusBadge status={selected.status} />
            <span>{formatPeriod(selected)}</span>
            <LiveBadge />
            <Link href={`/challenges/${selected.id}`} className="font-semibold text-primary-700 hover:underline">
              Xem chi tiết
            </Link>
          </div>
        )}
      </div>

      {selected ? (
        <ChallengeBoard key={selected.id} challengeId={selected.id} onDenied={handleDenied} />
      ) : (
        <LoadError
          title="Không xem được bảng xếp hạng này"
          message="Thử thách không tồn tại hoặc bạn không còn là thành viên. Hãy chọn thử thách khác ở trên."
        >
          {null}
        </LoadError>
      )}
    </div>
  );
}

function ChallengeBoard({ challengeId, onDenied }: { challengeId: number; onDenied: () => void }) {
  const { user } = useAuth();
  const myUserId = user?.id ?? null;
  const { board, change, activities, error, reload } = useLeaderboard(challengeId, myUserId, onDenied);

  if (!board) {
    if (!error) return <BoardSkeleton />;
    return (
      <LoadError title="Không tải được bảng xếp hạng" message={error.message}>
        <button type="button" onClick={reload} className={PRIMARY_BUTTON}>
          Thử lại
        </button>
      </LoadError>
    );
  }

  const { entries, me } = board;
  // Chưa đủ ba người có XP thì chưa có ai để đưa lên bục
  const withPodium = entries.length >= PODIUM_SIZE && entries[PODIUM_SIZE - 1].totalXp > 0;
  const rest = withPodium ? entries.slice(PODIUM_SIZE) : entries;
  const outside = me !== null && !entries.some((e) => e.userId === me.userId);

  return (
    <>
      {error && (
        <p role="alert" className="rounded-[12px] bg-amber-50 px-4 py-3 text-sm font-medium text-amber-900">
          Chưa đọc được thứ hạng mới nhất. {error.message}{" "}
          <button type="button" onClick={reload} className="font-semibold underline">
            Thử lại
          </button>
        </p>
      )}
      {me && <MyRankCard me={me} entries={entries} />}
      <div className="grid items-start gap-5 xl:grid-cols-[minmax(0,1fr)_20rem]">
        <div className="min-w-0 space-y-5">
          {withPodium && <Podium entries={entries.slice(0, PODIUM_SIZE)} myUserId={myUserId} change={change} />}
          {(rest.length > 0 || outside) && (
            <RankingList entries={rest} outsideMe={outside ? me : null} myUserId={myUserId} change={change} />
          )}
        </div>
        <ActivityFeed activities={activities} myUserId={myUserId} />
      </div>
    </>
  );
}

/** Khi mất kết nối thì header đã báo "Đang kết nối lại…". */
function LiveBadge() {
  if (useRealtimeStatus() !== "live") return null;
  return (
    <span className="inline-flex items-center gap-1.5 font-medium text-emerald-700">
      <span aria-hidden="true" className="size-2 rounded-full bg-emerald-500" />
      Tự cập nhật
    </span>
  );
}

function LeaderboardSkeleton() {
  return (
    <div className="space-y-5" aria-busy="true" aria-label="Đang tải bảng xếp hạng">
      <div className="h-32 animate-pulse rounded-[16px] bg-white" />
      <BoardSkeleton />
    </div>
  );
}

function BoardSkeleton() {
  return (
    <div className="space-y-5" aria-busy="true" aria-label="Đang tải thứ hạng">
      <div className="h-52 animate-pulse rounded-[16px] bg-white" />
      <div className="h-72 animate-pulse rounded-[16px] bg-white" />
    </div>
  );
}
