"use client";

import { useEffect, useId, useRef, type ReactNode } from "react";

interface DialogProps {
  title: string;
  onClose: () => void;
  /** Đang gửi dữ liệu: không cho đóng bằng Esc, nút ✕ hay bấm ra ngoài */
  busy?: boolean;
  size?: "sm" | "lg";
  children: ReactNode;
}

/**
 * Hộp thoại dựa trên thẻ <dialog>: trình duyệt tự giữ focus bên trong, chặn nội dung phía sau
 * và trả focus về nút đã mở khi đóng. Gắn component là mở, gỡ ra là đóng.
 * Phần tử có thuộc tính data-autofocus được focus khi mở.
 */
export function Dialog({ title, onClose, busy = false, size = "lg", children }: DialogProps) {
  const ref = useRef<HTMLDialogElement>(null);
  const titleId = useId();

  useEffect(() => {
    const dialog = ref.current;
    if (!dialog) return;
    if (!dialog.open) dialog.showModal();
    dialog.querySelector<HTMLElement>("[data-autofocus]")?.focus();
    const previousOverflow = document.body.style.overflow;
    document.body.style.overflow = "hidden";
    return () => {
      document.body.style.overflow = previousOverflow;
      dialog.close();
    };
  }, []);

  return (
    <dialog
      ref={ref}
      aria-labelledby={titleId}
      onCancel={(e) => {
        e.preventDefault();
        if (!busy) onClose();
      }}
      onMouseDown={(e) => {
        // Chỉ khi bấm đúng vùng nền mờ, không phải nội dung bên trong
        if (e.target === e.currentTarget && !busy) onClose();
      }}
      className={`m-auto max-h-[calc(100dvh-2rem)] w-[calc(100%-2rem)] flex-col overflow-hidden rounded-[20px] bg-white p-0 text-slate-900 shadow-2xl backdrop:bg-slate-900/50 backdrop:backdrop-blur-sm open:flex ${
        size === "sm" ? "max-w-md" : "max-w-2xl"
      }`}
    >
      <div className="flex shrink-0 items-center justify-between gap-4 border-b border-slate-200 px-5 py-4 sm:px-7">
        <h2 id={titleId} className="text-lg font-bold sm:text-xl">
          {title}
        </h2>
        <button
          type="button"
          onClick={onClose}
          disabled={busy}
          aria-label="Đóng"
          className="-mr-2 rounded-lg p-2 text-slate-500 hover:bg-slate-100 hover:text-slate-900 disabled:opacity-50"
        >
          <svg
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            strokeWidth="2"
            strokeLinecap="round"
            className="size-5"
            aria-hidden="true"
          >
            <path d="M6 6l12 12M18 6 6 18" />
          </svg>
        </button>
      </div>
      {children}
    </dialog>
  );
}
