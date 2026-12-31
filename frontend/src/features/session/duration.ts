/** Số giây của một đơn vị thời gian; null nếu thói quen không đo bằng thời gian (trang, cốc...). */
const UNIT_SECONDS: Record<string, number> = {
  giây: 1,
  phút: 60,
  phut: 60,
  min: 60,
  minute: 60,
  minutes: 60,
  giờ: 3600,
  gio: 3600,
  tiếng: 3600,
  hour: 3600,
  hours: 3600,
};

export function unitSeconds(unit: string): number | null {
  return UNIT_SECONDS[unit.trim().normalize("NFC").toLowerCase()] ?? null;
}

/** 402 → "06:42"; từ 1 giờ trở lên "1:06:42". */
export function formatClock(totalSec: number): string {
  const h = Math.floor(totalSec / 3600);
  const m = Math.floor((totalSec % 3600) / 60);
  const s = totalSec % 60;
  const two = (n: number) => String(n).padStart(2, "0");
  return h > 0 ? `${h}:${two(m)}:${two(s)}` : `${two(m)}:${two(s)}`;
}

/** Giá trị gợi ý khi check-in từ phiên: thời lượng thực nếu đơn vị là thời gian, ngược lại là mục tiêu. */
export function suggestedValue(elapsedSec: number, unit: string, targetValue: number): number {
  const seconds = unitSeconds(unit);
  return seconds === null ? targetValue : Math.max(1, Math.floor(elapsedSec / seconds));
}

/** Giờ:phút theo múi giờ người dùng. */
export function timeIn(timezone: string, iso: string): string {
  return new Intl.DateTimeFormat("vi-VN", {
    timeZone: timezone,
    hour: "2-digit",
    minute: "2-digit",
    hourCycle: "h23",
  }).format(new Date(iso));
}
