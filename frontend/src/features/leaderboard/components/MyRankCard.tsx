import type { LeaderboardEntry } from "@/types/leaderboard";

/** Thứ hạng của tôi và số XP còn thiếu để bằng người ngay phía trên. */
export function MyRankCard({ me, entries }: { me: LeaderboardEntry; entries: LeaderboardEntry[] }) {
  // Bằng điểm là cùng hạng, nên chỉ cần đuổi kịp
  const above = entries.findLast((e) => e.totalXp > me.totalXp);
  return (
    <section
      aria-label="Thứ hạng của bạn"
      className="flex items-center gap-4 rounded-[16px] bg-primary-600 p-5 text-white shadow-sm"
    >
      <span className="inline-flex h-14 min-w-14 shrink-0 items-center justify-center rounded-[12px] bg-white/15 px-2 text-xl font-extrabold">
        #{me.rank}
      </span>
      <div className="min-w-0">
        <p className="text-sm text-primary-100">Thứ hạng của bạn · {me.totalXp.toLocaleString("vi-VN")} XP</p>
        <p className="mt-0.5 font-semibold">
          {above
            ? `Cần thêm ${(above.totalXp - me.totalXp).toLocaleString("vi-VN")} XP để lên hạng #${above.rank}`
            : me.totalXp > 0
              ? "Bạn đang dẫn đầu!"
              : "Check-in để nhận những XP đầu tiên"}
        </p>
      </div>
    </section>
  );
}
