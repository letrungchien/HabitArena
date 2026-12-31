// Kiểu dữ liệu nhóm Sessions theo openapi.yaml (Session, FinishSessionRequest, FinishSessionResult)
import type { CheckInResult } from "@/types/check-in";

export type SessionStatus = "RUNNING" | "PAUSED" | "COMPLETED" | "CANCELLED" | "EXPIRED";

export interface Session {
  id: number;
  habitId: number;
  status: SessionStatus;
  startedAt: string;
  lastResumedAt: string | null;
  endedAt: string | null;
  /** Tổng giây đã chốt, không gồm đoạn đang chạy */
  accumulatedSec: number;
  /** Tổng giây thực tại serverTimeUtc, không gồm lúc tạm dừng */
  elapsedSec: number;
  expiresAt: string;
  serverTimeUtc: string;
}

export interface FinishSessionRequest {
  autoCheckIn: boolean;
  /** Bỏ trống = đạt đúng mục tiêu */
  achievedValue?: number;
  note?: string;
}

export interface FinishSessionResult {
  session: Session;
  checkIn: CheckInResult | null;
  /** Lý do không check-in được dù phiên đã hoàn thành */
  checkInSkippedReason: "CHECKIN_ALREADY_EXISTS" | "HABIT_NOT_DUE_TODAY" | null;
}
