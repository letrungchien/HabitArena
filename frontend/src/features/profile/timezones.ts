/**
 * Danh sách múi giờ IANA cho ô chọn múi giờ (US-03.2): gợi ý múi giờ của trình duyệt
 * và cho tìm kiếm theo tên hoặc độ lệch giờ (ví dụ "tokyo", "GMT+9").
 */

/**
 * Múi giờ mặc định: giờ Hà Nội (GMT+7). IANA không có mã "Asia/Hanoi";
 * cả Việt Nam dùng chung mã Asia/Ho_Chi_Minh, nên giá trị lưu ở server là mã này,
 * còn giao diện hiện tên dễ hiểu "Hà Nội (Việt Nam)".
 */
export const DEFAULT_TIMEZONE = "Asia/Ho_Chi_Minh";

/** Tên tiếng Việt hiển thị thay cho mã IANA, kèm từ khóa để tìm kiếm. */
const DISPLAY_NAMES: Record<string, { label: string; keywords: string }> = {
  "Asia/Ho_Chi_Minh": {
    label: "Hà Nội (Việt Nam)",
    keywords: "ha noi hanoi viet nam vietnam ho chi minh saigon sai gon",
  },
};

/** Tên cũ một số trình duyệt còn dùng → tên chuẩn đang lưu ở server. */
const TIMEZONE_ALIASES: Record<string, string> = {
  "Asia/Saigon": "Asia/Ho_Chi_Minh",
};

/** Dùng khi trình duyệt quá cũ, không có Intl.supportedValuesOf. */
const FALLBACK_TIMEZONES = [
  "Asia/Ho_Chi_Minh",
  "Asia/Bangkok",
  "Asia/Jakarta",
  "Asia/Singapore",
  "Asia/Kuala_Lumpur",
  "Asia/Manila",
  "Asia/Shanghai",
  "Asia/Hong_Kong",
  "Asia/Taipei",
  "Asia/Seoul",
  "Asia/Tokyo",
  "Asia/Kolkata",
  "Asia/Dubai",
  "Australia/Sydney",
  "Europe/London",
  "Europe/Paris",
  "Europe/Berlin",
  "Europe/Moscow",
  "America/New_York",
  "America/Chicago",
  "America/Denver",
  "America/Los_Angeles",
  "UTC",
];

export function canonicalTimezone(tz: string): string {
  return TIMEZONE_ALIASES[tz] ?? tz;
}

/** Múi giờ của trình duyệt, hoặc mặc định nếu không đọc được. */
export function detectBrowserTimezone(): string {
  try {
    const tz = Intl.DateTimeFormat().resolvedOptions().timeZone;
    return tz ? canonicalTimezone(tz) : DEFAULT_TIMEZONE;
  } catch {
    return DEFAULT_TIMEZONE;
  }
}

/** Độ lệch so với giờ UTC tại thời điểm hiện tại, ví dụ "GMT+7". */
export function offsetLabel(tz: string, at: Date = new Date()): string {
  try {
    const part = new Intl.DateTimeFormat("en-US", { timeZone: tz, timeZoneName: "shortOffset" })
      .formatToParts(at)
      .find((p) => p.type === "timeZoneName");
    return part?.value ?? "";
  } catch {
    return "";
  }
}

/** Số phút lệch so với UTC, dùng để sắp xếp danh sách. */
function offsetMinutes(label: string): number {
  const m = /GMT([+-])(\d{1,2})(?::(\d{2}))?/.exec(label);
  if (!m) return 0;
  const minutes = Number(m[2]) * 60 + Number(m[3] ?? 0);
  return m[1] === "-" ? -minutes : minutes;
}

/** Giờ hiện tại ở múi giờ đó, ví dụ "14:05". */
export function currentTimeIn(tz: string, at: Date = new Date()): string {
  try {
    return new Intl.DateTimeFormat("vi-VN", {
      timeZone: tz,
      hour: "2-digit",
      minute: "2-digit",
      hour12: false,
    }).format(at);
  } catch {
    return "";
  }
}

export interface TimezoneOption {
  id: string;
  /** "Asia / Ho Chi Minh" cho dễ đọc */
  label: string;
  offset: string;
  /** Chuỗi chữ thường để tìm kiếm */
  search: string;
}

/** Tên dễ đọc: "America/Argentina/Buenos_Aires" → "America / Argentina / Buenos Aires". */
export function prettyTimezone(tz: string): string {
  const vi = DISPLAY_NAMES[tz];
  if (vi) return vi.label;
  return tz.replaceAll("_", " ").split("/").join(" / ");
}

let cache: TimezoneOption[] | null = null;

export function listTimezones(): TimezoneOption[] {
  if (cache) return cache;
  let ids: string[];
  try {
    ids = Intl.supportedValuesOf("timeZone");
  } catch {
    ids = FALLBACK_TIMEZONES;
  }
  const unique = Array.from(new Set([...ids.map(canonicalTimezone), DEFAULT_TIMEZONE, "UTC"]));
  const now = new Date();
  cache = unique
    .map((id) => {
      const offset = offsetLabel(id, now);
      const label = prettyTimezone(id);
      return {
        id,
        label,
        offset,
        search: `${id} ${label} ${offset} ${DISPLAY_NAMES[id]?.keywords ?? ""}`
          .toLowerCase()
          .replaceAll("_", " "),
      };
    })
    // Hà Nội luôn đứng đầu danh sách, các múi giờ khác xếp theo độ lệch giờ
    .sort(
      (a, b) =>
        Number(b.id === DEFAULT_TIMEZONE) - Number(a.id === DEFAULT_TIMEZONE) ||
        offsetMinutes(a.offset) - offsetMinutes(b.offset) ||
        a.id.localeCompare(b.id),
    );
  return cache;
}

export function searchTimezones(query: string, options = listTimezones()): TimezoneOption[] {
  const q = query.trim().toLowerCase().replaceAll("_", " ");
  if (!q) return options;
  const words = q.split(/\s+/);
  return options.filter((o) => words.every((w) => o.search.includes(w)));
}
