import type { BoardChange } from "@/features/leaderboard/useLeaderboard";

/** "↑ 2" và "+26 XP" ngay sau khi bảng thay đổi. */
export function ChangeBadges({ userId, change }: { userId: number; change: BoardChange | null }) {
  const move = change?.moves[userId] ?? 0;
  const xp = change?.gain?.userId === userId ? change.gain.xp : 0;
  return (
    <>
      {move !== 0 && (
        <span
          className={`inline-flex shrink-0 rounded-full px-2 py-0.5 text-xs font-bold motion-safe:animate-check-pop ${
            move > 0 ? "bg-emerald-50 text-emerald-700" : "bg-red-50 text-red-700"
          }`}
        >
          <span aria-hidden="true">{move > 0 ? "↑" : "↓"}&nbsp;</span>
          <span className="sr-only">{move > 0 ? "Tăng" : "Giảm"} hạng: </span>
          {Math.abs(move)}
        </span>
      )}
      {xp > 0 && (
        <span className="inline-flex shrink-0 rounded-full bg-orange-500 px-2 py-0.5 text-xs font-bold text-white motion-safe:animate-check-pop">
          +{xp} XP
        </span>
      )}
    </>
  );
}
