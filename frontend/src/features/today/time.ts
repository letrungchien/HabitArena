"use client";

import { useEffect, useState } from "react";

/** Giờ và phút hiện tại theo múi giờ IANA của người dùng. */
export function clockIn(tz: string, at: Date = new Date()): { hour: number; minute: number } {
  try {
    const parts = new Intl.DateTimeFormat("en-GB", {
      timeZone: tz,
      hour: "2-digit",
      minute: "2-digit",
      hourCycle: "h23",
    }).formatToParts(at);
    const get = (type: string) => Number(parts.find((p) => p.type === type)?.value ?? 0);
    return { hour: get("hour"), minute: get("minute") };
  } catch {
    return { hour: at.getHours(), minute: at.getMinutes() };
  }
}

/** Lời chào theo buổi trong ngày. */
export function greetingFor(hour: number): { text: string; emoji: string } {
  if (hour < 5) return { text: "Khuya rồi", emoji: "🌙" };
  if (hour < 11) return { text: "Chào buổi sáng", emoji: "☀️" };
  if (hour < 13) return { text: "Chào buổi trưa", emoji: "🌤️" };
  if (hour < 18) return { text: "Chào buổi chiều", emoji: "👋" };
  return { text: "Chào buổi tối", emoji: "🌙" };
}

/** "Thứ Năm, 17/12/2026" theo múi giờ người dùng. */
export function formatToday(tz: string, at: Date = new Date()): string {
  try {
    const text = new Intl.DateTimeFormat("vi-VN", {
      timeZone: tz,
      weekday: "long",
      day: "2-digit",
      month: "2-digit",
      year: "numeric",
    }).format(at);
    return text.charAt(0).toUpperCase() + text.slice(1);
  } catch {
    return at.toLocaleDateString("vi-VN");
  }
}

/** Thời gian còn lại tới nửa đêm theo giờ địa phương, ví dụ "3 giờ 20 phút". */
export function timeUntilMidnight(tz: string, at: Date = new Date()): { hours: number; label: string } {
  const { hour, minute } = clockIn(tz, at);
  const left = 24 * 60 - (hour * 60 + minute);
  const h = Math.floor(left / 60);
  const m = left % 60;
  const label = h > 0 ? (m > 0 ? `${h} giờ ${m} phút` : `${h} giờ`) : `${m} phút`;
  return { hours: h, label };
}

/** Thời điểm hiện tại, tự cập nhật mỗi phút (đổi lời chào, đếm ngược nửa đêm). */
export function useNow(intervalMs = 60_000): Date {
  const [now, setNow] = useState(() => new Date());
  useEffect(() => {
    const id = setInterval(() => setNow(new Date()), intervalMs);
    return () => clearInterval(id);
  }, [intervalMs]);
  return now;
}
