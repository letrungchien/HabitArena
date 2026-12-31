import type { ReactNode } from "react";
import { TodayIcon, type TodayIconName } from "@/features/today/components/TodayIcons";

/** Khung chung của ba thẻ trên màn AI Coach. */
export function CoachCard({
  id,
  icon,
  title,
  subtitle,
  aside,
  highlight = false,
  children,
}: {
  id: string;
  icon: TodayIconName;
  title: string;
  subtitle: string;
  aside?: ReactNode;
  highlight?: boolean;
  children: ReactNode;
}) {
  return (
    <section
      aria-labelledby={id}
      className={`min-w-0 rounded-[16px] border border-slate-200/80 bg-white p-5 shadow-sm sm:p-6 ${
        highlight ? "border-t-4 border-t-primary-600" : ""
      }`}
    >
      <div className="flex items-center gap-3">
        <span
          className={`inline-flex size-11 shrink-0 items-center justify-center rounded-[12px] ${
            highlight ? "bg-primary-600 text-white" : "bg-primary-50 text-primary-700"
          }`}
        >
          <TodayIcon name={icon} className="size-6" />
        </span>
        <div className="min-w-0 flex-1">
          <h3 id={id} className="text-lg leading-snug font-bold text-slate-900">
            {title}
          </h3>
          <p className="truncate text-sm text-slate-600">{subtitle}</p>
        </div>
        {aside}
      </div>
      <div className="mt-5">{children}</div>
    </section>
  );
}
