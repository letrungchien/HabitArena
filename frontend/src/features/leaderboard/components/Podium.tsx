import { ChangeBadges } from "@/features/leaderboard/components/ChangeBadges";
import type { BoardChange } from "@/features/leaderboard/useLeaderboard";
import { ProfileAvatar } from "@/features/profile/components/ProfileAvatar";
import type { LeaderboardEntry } from "@/types/leaderboard";

// Đọc theo thứ tự 1, 2, 3 nhưng hiện 2, 1, 3 như bục nhận giải
const PLACE_STYLE = [
  "order-2 border-orange-300 ring-2 ring-orange-100 pt-6 pb-8",
  "order-1 mt-6 border-slate-200/80",
  "order-3 mt-6 border-slate-200/80",
];

/** Ba người đầu bảng. */
export function Podium({
  entries,
  myUserId,
  change,
}: {
  entries: LeaderboardEntry[];
  myUserId: number | null;
  change: BoardChange | null;
}) {
  return (
    <ol aria-label="Ba người dẫn đầu" className="grid grid-cols-3 items-start gap-2 sm:gap-4">
      {entries.map((entry, i) => (
        <li
          key={entry.userId}
          className={`relative flex min-w-0 flex-col items-center gap-2 rounded-[16px] border bg-white p-3 text-center shadow-sm sm:p-5 ${PLACE_STYLE[i]}`}
        >
          <span
            className={`absolute top-2 left-2 rounded-full px-2 py-1 text-xs font-bold sm:top-3 sm:left-3 sm:text-sm ${
              entry.rank === 1 ? "bg-orange-100 text-orange-800" : "bg-primary-50 text-primary-700"
            }`}
          >
            #{entry.rank}
          </span>
          <ProfileAvatar
            name={entry.displayName}
            url={entry.avatarUrl}
            className={i === 0 ? "mt-6 size-16 text-xl sm:mt-4 sm:size-20 sm:text-2xl" : "mt-6 size-12 text-base sm:mt-4 sm:size-16 sm:text-xl"}
          />
          <p className="line-clamp-2 w-full text-sm font-bold break-words text-slate-900 sm:text-base">
            {entry.displayName}
            {entry.userId === myUserId && <span className="font-normal text-slate-600"> (bạn)</span>}
          </p>
          <p className="text-sm font-bold text-orange-700 sm:text-lg">{entry.totalXp.toLocaleString("vi-VN")} XP</p>
          {entry.currentStreak !== null && (
            <p className="text-xs text-slate-600 sm:text-sm">
              <span aria-hidden="true">🔥 </span>Chuỗi {entry.currentStreak} ngày
            </p>
          )}
          <span className="flex min-h-5 flex-wrap justify-center gap-1">
            <ChangeBadges userId={entry.userId} change={change} />
          </span>
        </li>
      ))}
    </ol>
  );
}
