import { prettyTimezone } from "@/features/profile/timezones";
import { SampleBadge, TodayIcon } from "@/features/today/components/TodayIcons";
import type { LevelProgress } from "@/types/today";

const HERO_GRADIENT =
  "bg-[linear-gradient(135deg,#5B54E8_0%,#3525D6_40%,#5B33A8_75%,#7C3AED_100%)] bg-[length:200%_200%]";

interface TodayHeroProps {
  greeting: { text: string; emoji: string };
  name: string;
  dateLabel: string;
  timezone: string;
  clock: string;
  level: LevelProgress;
  doneCount: number;
  totalCount: number;
}

/** Băng chào đầu trang: lời chào theo giờ địa phương, ngày, cấp độ và thanh XP lên cấp. */
export function TodayHero({
  greeting,
  name,
  dateLabel,
  timezone,
  clock,
  level,
  doneCount,
  totalCount,
}: TodayHeroProps) {
  const span = Math.max(level.nextLevelXp - level.levelStartXp, 1);
  const into = Math.min(Math.max(level.totalXp - level.levelStartXp, 0), span);
  const pct = Math.round((into / span) * 100);
  const xpLeft = Math.max(level.nextLevelXp - level.totalXp, 0);
  const remaining = totalCount - doneCount;

  return (
    <section
      className={`relative overflow-hidden rounded-[20px] ${HERO_GRADIENT} p-5 text-white shadow-lg shadow-primary-600/20 motion-safe:animate-gradient-pan sm:p-7`}
    >
      {/* Đốm sáng trôi chậm + lưới chấm, giống panel đăng nhập */}
      <div
        aria-hidden="true"
        className="absolute -left-16 -top-20 size-64 rounded-full bg-sky-400/25 blur-3xl motion-safe:animate-drift"
      />
      <div
        aria-hidden="true"
        className="absolute -bottom-24 right-10 size-72 rounded-full bg-fuchsia-500/30 blur-3xl motion-safe:animate-drift"
        style={{ animationDelay: "-9s" }}
      />
      <div
        aria-hidden="true"
        className="absolute inset-0 bg-[radial-gradient(rgba(255,255,255,0.12)_1px,transparent_1px)] [background-size:22px_22px] [mask-image:linear-gradient(to_left,black,transparent_70%)]"
      />
      <div
        aria-hidden="true"
        className="pointer-events-none absolute -right-24 -top-24 hidden size-80 rounded-full border border-dashed border-white/15 motion-safe:animate-spin-slow sm:block"
      />

      <div className="relative flex flex-col gap-6 lg:flex-row lg:items-end lg:justify-between">
        <div className="min-w-0 motion-safe:animate-fade-up">
          <p className="flex flex-wrap items-center gap-x-3 gap-y-1 text-sm text-indigo-100/90">
            <span>{dateLabel}</span>
            <span className="inline-flex items-center gap-1 rounded-full bg-white/10 px-2.5 py-0.5 ring-1 ring-white/15">
              <TodayIcon name="clock" className="size-3.5" />
              {clock} · {prettyTimezone(timezone)}
            </span>
          </p>
          <h2 className="mt-2 text-2xl font-extrabold tracking-tight sm:text-[32px] sm:leading-tight">
            {greeting.text}, {name}{" "}
            <span className="inline-block motion-safe:animate-float">{greeting.emoji}</span>
          </h2>
          <p className="mt-2 max-w-xl text-[15px] text-indigo-100/90">
            {totalCount === 0 ? (
              <>Hôm nay không có thói quen nào đến lịch. Nghỉ ngơi hoặc tạo thói quen mới nhé!</>
            ) : remaining > 0 ? (
              <>
                Còn <strong className="font-semibold text-white">{remaining} thói quen</strong> cần
                hoàn thành hôm nay. Giữ chuỗi và leo hạng nào!
              </>
            ) : (
              <>Bạn đã check-in tất cả thói quen hôm nay. Tuyệt vời! 🎉</>
            )}
          </p>
        </div>

        <div
          className="w-full rounded-[16px] bg-white/10 p-4 ring-1 ring-white/20 backdrop-blur-sm motion-safe:animate-fade-up lg:w-80"
          style={{ animationDelay: "0.1s" }}
        >
          <div className="flex items-center justify-between gap-3">
            <span className="inline-flex items-center gap-2 font-semibold">
              <span className="inline-flex size-8 items-center justify-center rounded-[10px] bg-orange-400/90 text-white shadow-sm">
                <TodayIcon name="flame" className="size-4.5 motion-safe:animate-flicker" strokeWidth={2} />
              </span>
              Lv.{level.level}
              <span className="text-indigo-200">→</span>
              Lv.{level.level + 1}
              <SampleBadge className="bg-white/15 text-white" />
            </span>
            <span className="text-sm font-semibold text-orange-200">
              {level.totalXp.toLocaleString("vi-VN")} XP
            </span>
          </div>
          <div
            className="mt-3 h-2.5 overflow-hidden rounded-full bg-white/15"
            role="progressbar"
            aria-label="Tiến độ lên cấp"
            aria-valuemin={0}
            aria-valuemax={100}
            aria-valuenow={pct}
          >
            <div
              className="h-full origin-left rounded-full bg-[linear-gradient(90deg,#FDBA74,#FB923C)] transition-[width] duration-700 motion-safe:animate-grow-x"
              style={{ width: `${pct}%` }}
            />
          </div>
          <p className="mt-2 text-sm text-indigo-100/90">
            Còn <strong className="text-white">{xpLeft.toLocaleString("vi-VN")} XP</strong> để lên cấp
          </p>
        </div>
      </div>
    </section>
  );
}
