import Link from "next/link";
import { SampleBadge, TodayIcon } from "@/features/today/components/TodayIcons";
import type { ActiveChallenge, CoachTip } from "@/types/today";

/** Thẻ "Thử thách đang tham gia": tiến độ, số người, XP thưởng và hạng của mình. */
export function ChallengesCard({ challenges }: { challenges: ActiveChallenge[] }) {
  return (
    <section
      aria-labelledby="today-challenges-title"
      className="rounded-[16px] border border-slate-200/80 bg-white p-5 shadow-sm motion-safe:animate-fade-up sm:p-6"
      style={{ animationDelay: "0.35s" }}
    >
      <div className="flex items-center justify-between gap-3">
        <h2 id="today-challenges-title" className="text-lg font-bold leading-snug text-slate-900">
          Thử thách đang tham gia <SampleBadge className="bg-slate-100 align-middle text-slate-600" />
        </h2>
        <Link
          href="/challenges"
          className="shrink-0 whitespace-nowrap text-sm font-semibold text-primary-700 hover:underline"
        >
          Xem tất cả
        </Link>
      </div>

      {challenges.length === 0 ? (
        <div className="mt-4 rounded-[12px] bg-slate-50 p-4 text-sm text-slate-600">
          Bạn chưa tham gia thử thách nào.{" "}
          <Link href="/challenges" className="font-semibold text-primary-700 hover:underline">
            Nhập mã mời
          </Link>{" "}
          để thi đua cùng bạn bè.
        </div>
      ) : (
        <ul className="mt-4 space-y-3">
          {challenges.map((c) => {
            const pct = Math.min(100, Math.round((c.progress / c.goal) * 100));
            return (
              <li key={c.id}>
                <Link
                  href="/challenges"
                  className="block rounded-[14px] bg-primary-50/60 p-4 ring-1 ring-primary-100 transition hover:-translate-y-0.5 hover:bg-primary-50 hover:shadow-sm"
                >
                  <div className="flex items-center justify-between gap-3">
                    <span className="flex min-w-0 items-center gap-2.5 font-semibold text-slate-900">
                      <TodayIcon
                        name={c.icon}
                        className={`size-5 shrink-0 ${c.icon === "trophy" ? "text-amber-500" : "text-emerald-600"}`}
                        strokeWidth={2}
                      />
                      <span className="truncate">{c.name}</span>
                    </span>
                    <span className="shrink-0 text-sm font-bold text-primary-700">
                      {c.progress}/{c.goal}
                    </span>
                  </div>
                  <div className="mt-3 h-2 overflow-hidden rounded-full bg-white">
                    <div
                      className={`h-full origin-left rounded-full motion-safe:animate-grow-x ${
                        c.icon === "trophy" ? "bg-primary-600" : "bg-emerald-500"
                      }`}
                      style={{ width: `${pct}%` }}
                    />
                  </div>
                  <div className="mt-2 flex items-center justify-between gap-2 text-sm text-slate-600">
                    <span className="truncate">
                      {c.meta} · <span className="font-medium text-streak">+{c.rewardXp} XP</span>
                    </span>
                    <span
                      className={`shrink-0 rounded-full px-2 py-0.5 text-xs font-bold ${
                        c.rank === 1 ? "bg-amber-100 text-amber-800" : "bg-white text-primary-700"
                      }`}
                    >
                      {c.rank === 1 ? "🥇 " : ""}#{c.rank}/{c.participants}
                    </span>
                  </div>
                </Link>
              </li>
            );
          })}
        </ul>
      )}
    </section>
  );
}

/** Gợi ý từ AI Coach dựa trên khung giờ người dùng hay hoàn thành thói quen. */
export function CoachCard({ tip }: { tip: CoachTip }) {
  return (
    <section
      aria-labelledby="today-coach-title"
      className="relative overflow-hidden rounded-[16px] border border-slate-200/80 bg-white p-5 shadow-sm motion-safe:animate-fade-up sm:p-6"
      style={{ animationDelay: "0.45s" }}
    >
      <div
        aria-hidden="true"
        className="absolute -right-10 -top-10 size-32 rounded-full bg-fuchsia-300/20 blur-2xl motion-safe:animate-drift"
      />
      <div className="relative flex items-center gap-3">
        <span className="inline-flex size-12 shrink-0 items-center justify-center rounded-[14px] bg-[linear-gradient(135deg,#5B54E8,#7C3AED)] text-white shadow-md shadow-primary-600/25">
          <TodayIcon name="robot" className="size-6 motion-safe:animate-float" />
        </span>
        <div>
          <h2 id="today-coach-title" className="flex items-center gap-1.5 text-lg font-bold text-slate-900">
            Gợi ý từ AI Coach
            <TodayIcon name="sparkle" className="size-4 text-amber-500" />
            <SampleBadge />
          </h2>
          <p className="text-sm text-slate-500">Cá nhân hoá theo nhịp sinh hoạt</p>
        </div>
      </div>

      <p className="relative mt-4 rounded-[14px] bg-primary-50/60 p-4 leading-relaxed text-slate-700 ring-1 ring-primary-100">
        Bạn thường hoàn thành <strong className="text-primary-700">{tip.habitTitle}</strong> tốt nhất
        vào khung{" "}
        <strong className="text-slate-900">
          {tip.windowStart} – {tip.windowEnd}
        </strong>
        . Hãy bật phiên tập trung {tip.focusMinutes} phút để giữ nhịp nhé!
      </p>

      <Link
        href="/coach"
        className="relative mt-4 flex w-full items-center justify-center gap-2 rounded-[12px] bg-primary-600 px-5 py-3.5 font-semibold text-white shadow-sm transition hover:bg-primary-700 active:scale-[0.99]"
      >
        Xem đề xuất
        <TodayIcon name="chevron" className="size-4" strokeWidth={2.4} />
      </Link>
    </section>
  );
}
