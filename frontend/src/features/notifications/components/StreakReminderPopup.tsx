import Link from "next/link";
import { checkInUrl } from "@/features/notifications/format";
import { TodayIcon } from "@/features/today/components/TodayIcons";
import type { Notification } from "@/types/notification";

/** Cảnh báo sắp mất chuỗi vừa nhận qua WebSocket (US-09.2). Không tự ẩn vì hết ngày là mất chuỗi. */
export function StreakReminderPopup({
  reminders,
  onDismiss,
  onOpen,
}: {
  reminders: Notification[];
  onDismiss: (id: number) => void;
  onOpen: (id: number) => void;
}) {
  return (
    <div
      role="region"
      aria-label="Cảnh báo giữ chuỗi"
      aria-live="assertive"
      className="pointer-events-none fixed inset-x-4 top-20 z-40 space-y-3 sm:left-auto sm:w-96"
    >
      {reminders.map((reminder) => (
        <div
          key={reminder.id}
          className="pointer-events-auto flex items-start gap-3 rounded-[16px] border border-red-200 bg-white p-4 shadow-xl shadow-slate-900/10 motion-safe:animate-fade-up"
        >
          <span className="inline-flex size-10 shrink-0 items-center justify-center rounded-[12px] bg-red-600 text-white">
            <TodayIcon name="alert" className="size-5" strokeWidth={2} />
          </span>
          <div className="min-w-0 flex-1">
            <p className="font-semibold text-slate-900">{reminder.title}</p>
            <p className="mt-0.5 text-sm break-words text-slate-600">{reminder.message}</p>
            <Link
              href={checkInUrl(reminder)}
              onClick={() => onOpen(reminder.id)}
              className="mt-3 inline-flex rounded-[10px] bg-red-600 px-4 py-2 text-sm font-semibold text-white hover:bg-red-700 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red-600"
            >
              Check-in ngay
            </Link>
          </div>
          <button
            type="button"
            onClick={() => onDismiss(reminder.id)}
            aria-label={`Đóng cảnh báo: ${reminder.message}`}
            className="-mt-1 -mr-1 rounded-lg p-1.5 text-slate-500 hover:bg-slate-100 hover:text-slate-900"
          >
            ✕
          </button>
        </div>
      ))}
    </div>
  );
}
