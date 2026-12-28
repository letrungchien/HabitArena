import type { HabitTone } from "@/types/today";

/** Icon nét (stroke) cho màn Hôm nay, vẽ bằng SVG để không phụ thuộc thư viện ngoài. */
const PATHS: Record<string, React.ReactNode> = {
  run: (
    <>
      <circle cx="14" cy="4.5" r="1.8" />
      <path d="M7 21l3-5 3 2 1 4M10 16l1-5-3 1-2 3M11 11l3-2 2 3 3 1" />
    </>
  ),
  walk: (
    <>
      <circle cx="13" cy="4.5" r="1.8" />
      <path d="M9 21l2.5-6 2.5 2.5V21M11.5 15l1-6-3 2-1.5 3M12.5 9l2.5 3h3" />
    </>
  ),
  water: <path d="M12 3s6 6.4 6 11a6 6 0 0 1-12 0c0-4.6 6-11 6-11Zm-2.5 11.5a2.5 2.5 0 0 0 2.5 2.5" />,
  meditate: (
    <>
      <circle cx="12" cy="5" r="1.8" />
      <path d="M12 8v5M7 11l5 2 5-2M4 19c3-1 5-3 8-3s5 2 8 3M8 19.5l4-1.5 4 1.5" />
    </>
  ),
  book: (
    <path d="M3 5.5c2.7-1 5.7-1 9 1 3.3-2 6.3-2 9-1V19c-2.7-1-5.7-1-9 1-3.3-2-6.3-2-9-1V5.5ZM12 6.5V20M6 9h3M6 12h3M15 9h3M15 12h3" />
  ),
  language: <path d="M4 5h9M8.5 3v2M6 5c.5 3 2.5 5.5 5 7M11 5c-.5 3-3 6-6.5 8M13 21l4-9 4 9M14.3 18h5.4" />,
  briefcase: <path d="M4 8h16v11H4V8ZM9 8V5h6v3M4 13h16" />,
  dumbbell: <path d="M6.5 7v10M17.5 7v10M3.5 9.5v5M20.5 9.5v5M6.5 12h11" />,
  default: <path d="M5 12.5l4.5 4.5L19 7.5" />,
  trophy: (
    <path d="M8 4h8v5a4 4 0 0 1-8 0V4ZM8 6H4.5v1A3.5 3.5 0 0 0 8 10.5M16 6h3.5v1A3.5 3.5 0 0 1 16 10.5M12 13v4M8.5 20h7M10 17h4v3h-4z" />
  ),
  flame: (
    <path d="M12 2.5c.6 3-1.2 4.6-2.7 6.2C7.7 10.4 6.5 12 6.5 14.5a5.5 5.5 0 0 0 11 0c0-2.3-1-4-2.2-5.4-.3 1.4-1 2.4-2.1 2.9.4-3.4-.2-6.6-1.2-9.5Z" />
  ),
  bolt: <path d="M13 2.5 4.5 13.5H12l-1 8 8.5-11H12l1-8Z" />,
  trend: <path d="M3 17l6-6 4 4 8-8M15 7h6v6" />,
  alert: <path d="M12 3.5 2.5 20h19L12 3.5ZM12 10v4.5M12 17.2v.1" />,
  check: <path d="M5 12.5l4.5 4.5L19 7.5" />,
  play: <path d="M8 5.5v13l10-6.5-10-6.5Z" />,
  robot: (
    <>
      <rect x="4.5" y="8" width="15" height="11" rx="3" />
      <path d="M12 4v4M9 13h.01M15 13h.01M9.5 16h5M2.5 12.5v2.5M21.5 12.5v2.5" />
    </>
  ),
  sparkle: <path d="M12 3l1.8 5.2L19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8L12 3ZM19 16l.8 2.2L22 19l-2.2.8L19 22l-.8-2.2L16 19l2.2-.8L19 16Z" />,
  chevron: <path d="M9 6l6 6-6 6" />,
  clock: (
    <>
      <circle cx="12" cy="12" r="8.5" />
      <path d="M12 7.5V12l3 2" />
    </>
  ),
};

export type TodayIconName = keyof typeof PATHS;

export function TodayIcon({
  name,
  className = "size-5",
  strokeWidth = 1.8,
}: {
  name: TodayIconName;
  className?: string;
  strokeWidth?: number;
}) {
  return (
    <svg
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth={strokeWidth}
      strokeLinecap="round"
      strokeLinejoin="round"
      className={className}
      aria-hidden="true"
    >
      {PATHS[name] ?? PATHS.default}
    </svg>
  );
}

/** Đánh dấu phần đang hiện dữ liệu mẫu vì chưa có API. */
export function SampleBadge({ className = "bg-slate-100 text-slate-600" }: { className?: string }) {
  return (
    <span
      title="Dữ liệu mẫu, sẽ thay bằng số liệu thật khi tính năng hoàn thành"
      className={`inline-flex shrink-0 rounded-full px-2 py-0.5 text-xs font-medium ${className}`}
    >
      Mẫu
    </span>
  );
}

/** Màu ô icon theo tông của thói quen. */
export const TONE_TILE: Record<HabitTone, string> = {
  emerald: "bg-emerald-50 text-emerald-600",
  sky: "bg-sky-50 text-sky-600",
  indigo: "bg-primary-50 text-primary-600",
  rose: "bg-rose-50 text-rose-600",
  amber: "bg-amber-50 text-amber-600",
};
