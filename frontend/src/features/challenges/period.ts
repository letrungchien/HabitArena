import { formatDate } from "@/features/habits/schedule";
import type { Challenge, ChallengeStatus } from "@/types/challenge";

export const STATUS_LABEL: Record<ChallengeStatus, string> = {
  UPCOMING: "Sắp diễn ra",
  ACTIVE: "Đang diễn ra",
  COMPLETED: "Đã kết thúc",
  CANCELLED: "Đã hủy",
};

/** Đã kết thúc hoặc bị hủy: không sửa, không cộng XP nữa. */
export function isClosed(challenge: Challenge): boolean {
  return challenge.status === "COMPLETED" || challenge.status === "CANCELLED";
}

/** Số ngày từ `from` đến `to` (YYYY-MM-DD). Tính theo UTC để không lệch khi đổi giờ mùa hè. */
function daysBetween(from: string, to: string): number {
  return Math.round((Date.parse(`${to}T00:00:00Z`) - Date.parse(`${from}T00:00:00Z`)) / 86_400_000);
}

export function formatPeriod({ startDate, endDate }: Challenge): string {
  return `${formatDate(startDate)} – ${formatDate(endDate)}`;
}

export interface TimeProgress {
  /** Ngày thứ mấy của thử thách, tính cả hôm nay */
  day: number;
  total: number;
  percent: number;
}

/** Thời gian đã trôi qua của thử thách (không phải thành tích check-in của người dùng). */
export function timeProgress(challenge: Challenge, today: string): TimeProgress {
  const total = daysBetween(challenge.startDate, challenge.endDate) + 1;
  let day = 0;
  if (challenge.status === "COMPLETED") day = total;
  // Trạng thái theo múi giờ của chủ thử thách, có thể lệch một ngày so với người xem
  else if (challenge.status === "ACTIVE")
    day = Math.min(total, Math.max(1, daysBetween(challenge.startDate, today) + 1));
  return { day, total, percent: Math.round((day / total) * 100) };
}

/** "Bắt đầu sau 3 ngày", "Còn 5 ngày"... */
export function timeNote(challenge: Challenge, today: string): string {
  switch (challenge.status) {
    case "UPCOMING": {
      const days = daysBetween(today, challenge.startDate);
      return days <= 0 ? "Sắp bắt đầu" : days === 1 ? "Bắt đầu vào ngày mai" : `Bắt đầu sau ${days} ngày`;
    }
    case "ACTIVE": {
      const { day, total } = timeProgress(challenge, today);
      return day === total ? "Hôm nay là ngày cuối" : `Còn ${total - day} ngày`;
    }
    case "COMPLETED":
      return `Kết thúc ngày ${formatDate(challenge.endDate)}`;
    case "CANCELLED":
      return "Chủ thử thách đã hủy";
  }
}
