"use client";

import { useRealtimeStatus } from "@/hooks/useRealtimeStatus";

/** Chỉ hiện khi mất kết nối WebSocket và đang thử lại. Trên điện thoại chỉ còn chấm vàng cho đủ chỗ. */
export function ConnectionBadge() {
  const reconnecting = useRealtimeStatus() === "reconnecting";
  return (
    <span role="status">
      {reconnecting && (
        <span className="inline-flex items-center gap-2 rounded-full bg-amber-50 p-2 text-sm font-medium text-amber-900 ring-1 ring-amber-200 sm:px-3 sm:py-1">
          <span aria-hidden="true" className="size-2 rounded-full bg-amber-500 motion-safe:animate-pulse" />
          <span className="max-sm:sr-only">Đang kết nối lại…</span>
        </span>
      )}
    </span>
  );
}
