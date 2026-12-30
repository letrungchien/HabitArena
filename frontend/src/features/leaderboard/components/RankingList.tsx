import { ChangeBadges } from "@/features/leaderboard/components/ChangeBadges";
import type { BoardChange } from "@/features/leaderboard/useLeaderboard";
import { ProfileAvatar } from "@/features/profile/components/ProfileAvatar";
import type { LeaderboardEntry } from "@/types/leaderboard";

/** Các hạng còn lại; người xem ở ngoài top thì có thêm dòng của họ ở cuối. */
export function RankingList({
  entries,
  outsideMe,
  myUserId,
  change,
}: {
  entries: LeaderboardEntry[];
  outsideMe: LeaderboardEntry | null;
  myUserId: number | null;
  change: BoardChange | null;
}) {
  return (
    <section
      aria-label="Thứ hạng"
      className="overflow-hidden rounded-[16px] border border-slate-200/80 bg-white shadow-sm"
    >
      <ol className="divide-y divide-slate-100">
        {entries.map((entry) => (
          <Row key={entry.userId} entry={entry} mine={entry.userId === myUserId} change={change} />
        ))}
        {outsideMe && (
          <>
            <li aria-hidden="true" className="py-1 text-center text-slate-400">
              ···
            </li>
            <Row entry={outsideMe} mine change={change} />
          </>
        )}
      </ol>
    </section>
  );
}

function Row({ entry, mine, change }: { entry: LeaderboardEntry; mine: boolean; change: BoardChange | null }) {
  const gained = change?.gain?.userId === entry.userId;
  return (
    <li
      className={`flex items-center gap-3 px-4 py-3 transition-colors duration-700 sm:gap-4 sm:px-6 ${
        gained ? "bg-orange-50" : mine ? "bg-primary-50" : ""
      }`}
    >
      <span className={`w-9 shrink-0 font-bold ${mine ? "text-primary-700" : "text-slate-600"}`}>#{entry.rank}</span>
      <ProfileAvatar name={entry.displayName} url={entry.avatarUrl} className="size-10 text-sm" />
      <div className="min-w-0 flex-1">
        <p className="flex flex-wrap items-center gap-x-2 gap-y-1">
          <span className="min-w-0 font-semibold break-words text-slate-900">
            {entry.displayName}
            {mine && <span className="font-normal text-slate-600"> (bạn)</span>}
          </span>
          <ChangeBadges userId={entry.userId} change={change} />
        </p>
        <p className="mt-0.5 text-sm text-slate-600">
          {entry.currentStreak === null ? "Chưa có check-in được tính" : `🔥 Chuỗi ${entry.currentStreak} ngày`}
        </p>
      </div>
      <span className="shrink-0 font-bold text-slate-900">{entry.totalXp.toLocaleString("vi-VN")} XP</span>
    </li>
  );
}
