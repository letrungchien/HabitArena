"use client";

import { useEffect, useState } from "react";
import { SampleBadge, TodayIcon, type TodayIconName } from "@/features/today/components/TodayIcons";
import type { TodayStats, WeeklyXp } from "@/types/today";

interface StatCardsProps {
  stats: TodayStats;
  xp: WeeklyXp;
  doneCount: number;
  totalCount: number;
}

/** Hàng 4 thẻ số liệu: tiến độ hôm nay, chuỗi dài nhất, XP tuần, tỷ lệ hoàn thành 7 ngày. */
export function StatCards({ stats, xp, doneCount, totalCount }: StatCardsProps) {
  const ratio = totalCount > 0 ? doneCount / totalCount : 0;
  const pct = Math.round(ratio * 100);

  return (
    <div className="grid grid-cols-2 gap-3 sm:gap-4 xl:grid-cols-4">
      <StatCard index={0} label="Tiến độ hôm nay" aside={<ProgressRing pct={pct} />}>
        <p className="text-2xl font-extrabold text-slate-900 sm:text-[30px]">
          {doneCount}/{totalCount}
          <span className="ml-1.5 text-sm font-bold text-primary-600 sm:hidden">{pct}%</span>
        </p>
        <p className="mt-1 text-sm leading-snug font-medium text-emerald-600">
          {ratio >= 1
            ? "Xong cả ngày!"
            : ratio >= 0.5
              ? "Đang giữ nhịp tốt"
              : ratio > 0
                ? "Tiếp tục nào!"
                : "Bắt đầu thôi!"}
        </p>
      </StatCard>

      <StatCard index={1} label="Chuỗi dài nhất" icon="flame" iconClass="bg-orange-50 text-streak">
        <p className="whitespace-nowrap text-2xl font-extrabold text-streak sm:text-[30px]">
          <span className="inline-block motion-safe:animate-flicker" aria-hidden="true">
            🔥
          </span>{" "}
          {stats.bestStreak} ngày
        </p>
        <p className="mt-1 text-sm leading-snug text-slate-500">
          {stats.bestStreakIsRecord ? "Bằng kỷ lục cá nhân" : "Cố lên để phá kỷ lục"}
        </p>
      </StatCard>

      <StatCard index={2} label="XP tuần này" icon="bolt" iconClass="bg-primary-50 text-primary-600">
        <p className="text-2xl font-extrabold text-slate-900 sm:text-[30px]">
          +{xp.amount.toLocaleString("vi-VN")} <SampleBadge className="bg-slate-100 align-middle text-slate-600" />
        </p>
        <p
          className={`mt-1 text-sm leading-snug font-medium ${
            xp.changePct >= 0 ? "text-streak" : "text-slate-500"
          }`}
        >
          {xp.changePct >= 0 ? "+" : ""}
          {xp.changePct}% so với tuần trước
        </p>
      </StatCard>

      <StatCard
        index={3}
        label="Hoàn thành 7 ngày"
        icon="trend"
        iconClass="bg-emerald-50 text-emerald-600"
      >
        <p className="text-2xl font-extrabold text-slate-900 sm:text-[30px]">
          {Math.round(stats.completionRate7d * 100)}%
        </p>
        <p className="mt-1 text-sm leading-snug font-medium text-emerald-600">
          Xong hết {stats.completedDays7d}/7 ngày
        </p>
      </StatCard>
    </div>
  );
}

function StatCard({
  index,
  label,
  icon,
  iconClass,
  aside,
  children,
}: {
  index: number;
  label: string;
  icon?: TodayIconName;
  iconClass?: string;
  aside?: React.ReactNode;
  children: React.ReactNode;
}) {
  return (
    <section
      className="group min-w-0 rounded-[16px] border border-slate-200/80 bg-white p-4 shadow-sm transition hover:-translate-y-0.5 hover:shadow-md motion-safe:animate-fade-up sm:p-5"
      style={{ animationDelay: `${0.05 + index * 0.06}s` }}
    >
      <div className="flex items-center justify-between gap-3">
        <div className="min-w-0">
          <h3 className="truncate text-sm text-slate-600">{label}</h3>
          <div className="mt-1.5">{children}</div>
        </div>
        {aside}
        {icon && (
          <span
            className={`hidden size-12 shrink-0 items-center justify-center rounded-[14px] transition-transform group-hover:-rotate-6 group-hover:scale-110 sm:inline-flex xl:hidden 2xl:inline-flex ${iconClass}`}
          >
            <TodayIcon name={icon} className="size-6" strokeWidth={2} />
          </span>
        )}
      </div>
    </section>
  );
}

/** Vòng tiến độ, chạy từ 0 lên giá trị khi vừa hiện. */
function ProgressRing({ pct }: { pct: number }) {
  const [shown, setShown] = useState(0);
  useEffect(() => {
    const id = requestAnimationFrame(() => setShown(pct));
    return () => cancelAnimationFrame(id);
  }, [pct]);

  const r = 26;
  const c = 2 * Math.PI * r;
  return (
    <div
      className="relative hidden size-[72px] shrink-0 sm:block"
      role="img"
      aria-label={`Đã xong ${pct}%`}
    >
      <svg viewBox="0 0 64 64" className="size-full -rotate-90">
        <circle cx="32" cy="32" r={r} fill="none" stroke="#E0E7FF" strokeWidth="6" />
        <circle
          cx="32"
          cy="32"
          r={r}
          fill="none"
          stroke="#4F46E5"
          strokeWidth="6"
          strokeLinecap="round"
          strokeDasharray={c}
          strokeDashoffset={c * (1 - shown / 100)}
          className="transition-[stroke-dashoffset] duration-1000 ease-out"
        />
      </svg>
      <span className="absolute inset-0 flex items-center justify-center text-sm font-bold text-primary-700">
        {pct}%
      </span>
    </div>
  );
}
