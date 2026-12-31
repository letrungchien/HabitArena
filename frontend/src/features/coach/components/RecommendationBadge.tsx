import type { RecommendationStatus } from "@/types/coach";

const STYLE: Record<RecommendationStatus | "OUTDATED", { label: string; className: string }> = {
  PENDING_CONFIRMATION: { label: "Chờ xác nhận", className: "bg-amber-50 text-amber-800" },
  ACCEPTED: { label: "✓ Đã áp dụng", className: "bg-emerald-50 text-emerald-700" },
  REJECTED: { label: "✕ Đã từ chối", className: "bg-red-50 text-red-700" },
  OUTDATED: { label: "Đã cũ", className: "bg-slate-100 text-slate-600" },
};

/** OUTDATED chỉ có ở giao diện: đề xuất đang chờ nhưng đã có đề xuất mới hơn thay thế. */
export function RecommendationBadge({ status }: { status: RecommendationStatus | "OUTDATED" }) {
  return (
    <span
      className={`inline-flex shrink-0 rounded-full px-2.5 py-1 text-xs font-semibold whitespace-nowrap ${STYLE[status].className}`}
    >
      {STYLE[status].label}
    </span>
  );
}
