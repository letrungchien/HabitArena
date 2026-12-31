import { CoachCard } from "@/features/coach/components/CoachCard";
import { RecommendationBadge } from "@/features/coach/components/RecommendationBadge";
import { formatDays, sameDays } from "@/features/habits/schedule";
import { dayLabel, localDay } from "@/features/notifications/format";
import type { Recommendation } from "@/types/coach";
import type { Habit } from "@/types/habit";

interface HistoryCardProps {
  /** Mới nhất trước */
  items: Recommendation[];
  habits: Habit[];
  timezone: string;
  hasMore: boolean;
  loadingMore: boolean;
  onLoadMore: () => void;
}

function changeText(item: Recommendation, unit: string): string {
  const parts: string[] = [];
  if (item.suggestedTarget !== item.currentTarget) {
    parts.push(
      `${item.currentTarget.toLocaleString("vi-VN")} → ${item.suggestedTarget.toLocaleString("vi-VN")} ${unit}`.trim(),
    );
  }
  if (!sameDays(item.suggestedDays, item.currentDays)) parts.push(formatDays(item.suggestedDays));
  return parts.join(" · ") || "Giữ nguyên mục tiêu";
}

/** Các đề xuất trước đây của mọi thói quen. */
export function HistoryCard({ items, habits, timezone, hasMore, loadingMore, onLoadMore }: HistoryCardProps) {
  const today = localDay(new Date(), timezone);
  return (
    <CoachCard id="coach-history-title" icon="clock" title="Lịch sử đề xuất" subtitle="Của tất cả thói quen">
      {items.length === 0 ? (
        <p className="rounded-[14px] bg-slate-50 p-4 text-sm text-slate-600">Các lần phân tích sẽ được lưu ở đây.</p>
      ) : (
        <ul className="space-y-3">
          {items.map((item, i) => {
            const habit = habits.find((h) => h.id === item.habitId);
            const replaced =
              item.status === "PENDING_CONFIRMATION" && items.slice(0, i).some((n) => n.habitId === item.habitId);
            return (
              <li key={item.id} className="rounded-[14px] bg-primary-50/60 p-4">
                <div className="flex items-start justify-between gap-3">
                  <p className="min-w-0 font-semibold break-words text-slate-900">{habit?.title ?? "Thói quen"}</p>
                  <RecommendationBadge status={replaced ? "OUTDATED" : item.status} />
                </div>
                <p className="mt-1 text-sm break-words text-slate-700">{changeText(item, habit?.unit ?? "")}</p>
                <p className="mt-1 text-sm text-slate-500">
                  {dayLabel(localDay(new Date(item.createdAt), timezone), today)}
                </p>
              </li>
            );
          })}
        </ul>
      )}
      {hasMore && (
        <button
          type="button"
          onClick={onLoadMore}
          disabled={loadingMore}
          className="mt-4 w-full rounded-[12px] py-2.5 text-sm font-semibold text-primary-700 hover:bg-primary-50 disabled:opacity-60"
        >
          {loadingMore ? "Đang tải..." : "Xem thêm"}
        </button>
      )}
    </CoachCard>
  );
}
