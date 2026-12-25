import type { FrequencyType, HabitSchedule, Weekday } from "@/types/habit";

export const WEEKDAYS: { value: Weekday; short: string; label: string }[] = [
  { value: "MON", short: "T2", label: "Thứ Hai" },
  { value: "TUE", short: "T3", label: "Thứ Ba" },
  { value: "WED", short: "T4", label: "Thứ Tư" },
  { value: "THU", short: "T5", label: "Thứ Năm" },
  { value: "FRI", short: "T6", label: "Thứ Sáu" },
  { value: "SAT", short: "T7", label: "Thứ Bảy" },
  { value: "SUN", short: "CN", label: "Chủ nhật" },
];

export const EVERY_DAY: Weekday[] = WEEKDAYS.map((d) => d.value);

export const DAY_PRESETS: { label: string; days: Weekday[] }[] = [
  { label: "Mỗi ngày", days: EVERY_DAY },
  { label: "T2 – T6", days: EVERY_DAY.slice(0, 5) },
  { label: "Cuối tuần", days: EVERY_DAY.slice(5) },
];

export function sameDays(a: Weekday[], b: Weekday[]): boolean {
  return a.length === b.length && a.every((d) => b.includes(d));
}

/** Người dùng chỉ chọn ngày; kiểu lặp suy ra từ số ngày: 7 = hằng ngày, 1 = hằng tuần, còn lại tùy chọn. */
export function frequencyOf(days: Weekday[]): FrequencyType {
  if (days.length === EVERY_DAY.length) return "DAILY";
  return days.length === 1 ? "WEEKLY" : "CUSTOM";
}

/** "Mỗi ngày", "T2 – T6", "Cuối tuần" hoặc "T2, T4, T6". */
export function formatDays(days: Weekday[]): string {
  const preset = DAY_PRESETS.find((p) => sameDays(p.days, days));
  if (preset) return preset.label;
  return WEEKDAYS.filter((d) => days.includes(d.value))
    .map((d) => d.short)
    .join(", ");
}

/** "2026-12-23" → "23/12/2026". */
export function formatDate(isoDate: string): string {
  return isoDate.split("-").reverse().join("/");
}

/** Ngày hôm nay (YYYY-MM-DD) theo múi giờ IANA. */
export function todayIn(timezone: string): string {
  const format = (timeZone?: string) => {
    const parts = new Intl.DateTimeFormat("en-GB", {
      timeZone,
      year: "numeric",
      month: "2-digit",
      day: "2-digit",
    }).formatToParts(new Date());
    const get = (type: string) => parts.find((p) => p.type === type)?.value ?? "";
    return `${get("year")}-${get("month")}-${get("day")}`;
  };
  try {
    return format(timezone);
  } catch {
    return format();
  }
}

/** Ghi chú khoảng ngày khi lịch chưa bắt đầu, có ngày kết thúc hoặc đã hết hạn; bình thường thì null. */
export function periodNote(schedule: HabitSchedule, today: string): string | null {
  if (schedule.startDate > today) return `Bắt đầu ${formatDate(schedule.startDate)}`;
  if (!schedule.endDate) return null;
  return schedule.endDate < today
    ? `Đã kết thúc ${formatDate(schedule.endDate)}`
    : `Đến ${formatDate(schedule.endDate)}`;
}
