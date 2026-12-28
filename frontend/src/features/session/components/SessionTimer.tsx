import { formatClock } from "@/features/session/duration";

const RADIUS = 92;
const CIRCUMFERENCE = 2 * Math.PI * RADIUS;

/** Đồng hồ tròn. targetSec null = thói quen không đo bằng thời gian nên không có vòng tiến độ. */
export function SessionTimer({
  elapsedSec,
  targetSec,
  paused,
}: {
  elapsedSec: number;
  targetSec: number | null;
  paused: boolean;
}) {
  const ratio = targetSec ? Math.min(1, elapsedSec / targetSec) : 0;
  const reached = targetSec !== null && elapsedSec >= targetSec;

  return (
    <div className="relative mx-auto aspect-square w-full max-w-[17rem] sm:max-w-[20rem]">
      <svg viewBox="0 0 200 200" className="size-full -rotate-90" aria-hidden="true">
        <circle cx="100" cy="100" r={RADIUS} fill="none" strokeWidth="12" className="stroke-primary-100" />
        {ratio > 0 && (
          <circle
            cx="100"
            cy="100"
            r={RADIUS}
            fill="none"
            strokeWidth="12"
            strokeLinecap="round"
            strokeDasharray={CIRCUMFERENCE}
            strokeDashoffset={CIRCUMFERENCE * (1 - ratio)}
            className={`transition-[stroke-dashoffset] duration-500 ${reached ? "stroke-emerald-500" : "stroke-primary-600"}`}
          />
        )}
      </svg>
      <div className="absolute inset-0 flex flex-col items-center justify-center">
        <p
          role="timer"
          aria-label="Thời gian tập trung"
          className={`text-5xl font-extrabold tracking-tight tabular-nums sm:text-6xl ${paused ? "text-slate-400" : "text-slate-900"}`}
        >
          {formatClock(elapsedSec)}
        </p>
        {targetSec !== null && (
          <p className={`mt-2 font-semibold ${reached ? "text-emerald-700" : "text-slate-500"}`}>
            {reached ? "Đã đạt mục tiêu 🎉" : `/ ${formatClock(targetSec)}`}
          </p>
        )}
      </div>
    </div>
  );
}
