import { clockIn } from "@/features/today/time";
import type { Notification } from "@/types/notification";

/** Mở trang Hôm nay tại đúng thói quen cần check-in (US-09.3). Chỉ dùng với STREAK_AT_RISK. */
export function checkInUrl(reminder: Notification): string {
  return `/today?habit=${reminder.refId}`;
}

/** Ngày (YYYY-MM-DD) của một thời điểm theo múi giờ người dùng. */
export function localDay(at: Date, timezone: string): string {
  return new Intl.DateTimeFormat("en-CA", {
    timeZone: timezone,
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  }).format(at);
}

/** "Hôm nay", "Hôm qua" hoặc "28/12/2026". */
export function dayLabel(day: string, today: string): string {
  if (day === today) return "Hôm nay";
  if (Date.parse(today) - Date.parse(day) === 86_400_000) return "Hôm qua";
  return day.split("-").reverse().join("/");
}

/** Trong vòng một giờ: "15 phút trước". Lâu hơn: giờ địa phương "19:30". */
export function timeLabel(createdAt: string, now: Date, timezone: string): string {
  const at = new Date(createdAt);
  const minutes = Math.floor((now.getTime() - at.getTime()) / 60_000);
  if (minutes < 1) return "Vừa xong";
  if (minutes < 60) return `${minutes} phút trước`;
  const { hour, minute } = clockIn(timezone, at);
  return `${String(hour).padStart(2, "0")}:${String(minute).padStart(2, "0")}`;
}
