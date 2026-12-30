"use client";

import type { ReactNode } from "react";
import { Dialog } from "@/components/ui/Dialog";
import { STATUS_LABEL } from "@/features/challenges/period";
import type { ChallengeStatus } from "@/types/challenge";

const STATUS_STYLE: Record<ChallengeStatus, string> = {
  UPCOMING: "bg-sky-50 text-sky-700",
  ACTIVE: "bg-emerald-50 text-emerald-700",
  COMPLETED: "bg-slate-100 text-slate-700",
  CANCELLED: "bg-red-50 text-red-700",
};

export function StatusBadge({ status }: { status: ChallengeStatus }) {
  return (
    <span className={`inline-flex shrink-0 rounded-full px-2.5 py-1 text-xs font-semibold ${STATUS_STYLE[status]}`}>
      {STATUS_LABEL[status]}
    </span>
  );
}

/** Khung lỗi thay cho cả trang khi không tải được dữ liệu. */
export function LoadError({ title, message, children }: { title: string; message: string; children: ReactNode }) {
  return (
    <section className="rounded-[var(--radius-card)] border border-red-200 bg-white p-8 text-center">
      <p className="text-lg font-semibold text-slate-900">{title}</p>
      <p className="mt-2 text-slate-600">{message}</p>
      <div className="mt-5 flex flex-wrap items-center justify-center gap-4">{children}</div>
    </section>
  );
}

/** Lỗi chung của form và hàng nút ở chân hộp thoại. */
export function DialogFooter({
  error,
  busy,
  onClose,
  children,
}: {
  error: string | null;
  busy: boolean;
  onClose: () => void;
  /** Nút chính */
  children: ReactNode;
}) {
  return (
    <div className="shrink-0 border-t border-slate-200 bg-slate-50 px-5 py-4 sm:px-7">
      {error && (
        <p role="alert" className="mb-3 rounded-[12px] bg-red-50 px-4 py-3 text-sm font-medium text-red-700">
          {error}
        </p>
      )}
      <div className="flex justify-end gap-3">
        <button
          type="button"
          onClick={onClose}
          disabled={busy}
          className="rounded-[12px] border border-slate-300 bg-white px-5 py-3 font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-60"
        >
          Đóng
        </button>
        {children}
      </div>
    </div>
  );
}

export const PRIMARY_BUTTON =
  "inline-flex shrink-0 items-center justify-center gap-2 rounded-[12px] bg-primary-600 px-5 py-3 font-semibold text-white hover:bg-primary-700 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary-600 disabled:cursor-not-allowed disabled:opacity-60";

export const SECONDARY_BUTTON =
  "inline-flex shrink-0 items-center justify-center gap-2 rounded-[12px] border border-slate-300 bg-white px-5 py-3 font-semibold text-slate-700 hover:bg-slate-50 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary-600 disabled:cursor-not-allowed disabled:opacity-60";

/** Hỏi lại trước thao tác không hoàn tác được (hủy, rời, đổi mã mời). */
export function ConfirmDialog({
  title,
  confirmLabel,
  busyLabel,
  busy,
  error,
  danger = false,
  onClose,
  onConfirm,
  children,
}: {
  title: string;
  confirmLabel: string;
  busyLabel: string;
  busy: boolean;
  error: string | null;
  danger?: boolean;
  onClose: () => void;
  onConfirm: () => void;
  children: ReactNode;
}) {
  return (
    <Dialog title={title} size="sm" onClose={onClose} busy={busy}>
      <div className="space-y-3 px-5 py-5 text-slate-700 sm:px-7">{children}</div>
      <DialogFooter error={error} busy={busy} onClose={onClose}>
        <button
          type="button"
          onClick={onConfirm}
          disabled={busy}
          className={
            danger
              ? "rounded-[12px] bg-red-600 px-5 py-3 font-semibold text-white hover:bg-red-700 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red-600 disabled:opacity-60"
              : PRIMARY_BUTTON
          }
        >
          {busy ? busyLabel : confirmLabel}
        </button>
      </DialogFooter>
    </Dialog>
  );
}
