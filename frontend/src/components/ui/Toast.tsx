"use client";

import { useCallback, useEffect, useRef, useState } from "react";

export interface ToastMessage {
  id: number;
  type: "success" | "error";
  text: string;
}

/** Trạng thái một thông báo nổi tự ẩn sau vài giây. */
export function useToast(durationMs = 3500) {
  const [toast, setToast] = useState<ToastMessage | null>(null);
  const timer = useRef<ReturnType<typeof setTimeout> | null>(null);

  const show = useCallback(
    (type: ToastMessage["type"], text: string) => {
      if (timer.current) clearTimeout(timer.current);
      setToast({ id: Date.now(), type, text });
      timer.current = setTimeout(() => setToast(null), durationMs);
    },
    [durationMs],
  );

  useEffect(() => () => {
    if (timer.current) clearTimeout(timer.current);
  }, []);

  return { toast, show, dismiss: () => setToast(null) };
}

/** Thông báo nổi ở cuối màn hình (trên menu đáy khi dùng điện thoại). */
export function Toast({ toast, onDismiss }: { toast: ToastMessage | null; onDismiss: () => void }) {
  return (
    <div
      aria-live="polite"
      className="pointer-events-none fixed inset-x-0 bottom-24 z-50 flex justify-center px-4 md:bottom-8"
    >
      {toast && (
        <div
          key={toast.id}
          role={toast.type === "error" ? "alert" : "status"}
          className={`pointer-events-auto flex max-w-md items-start gap-3 rounded-[12px] px-4 py-3 text-[15px] font-medium shadow-lg ${
            toast.type === "error" ? "bg-red-600 text-white" : "bg-slate-900 text-white"
          }`}
        >
          <span aria-hidden="true">{toast.type === "error" ? "⚠" : "✓"}</span>
          <span className="flex-1">{toast.text}</span>
          <button
            type="button"
            onClick={onDismiss}
            aria-label="Đóng thông báo"
            className="-mr-1 rounded px-1 text-white/80 hover:text-white"
          >
            ✕
          </button>
        </div>
      )}
    </div>
  );
}
