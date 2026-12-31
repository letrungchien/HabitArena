// Kiểu dữ liệu nhóm AI Coach theo openapi.yaml (Recommendation, ConfirmRecommendationResponse)
import type { Habit, Weekday } from "@/types/habit";

export type RecommendationStatus = "PENDING_CONFIRMATION" | "ACCEPTED" | "REJECTED";

export interface Recommendation {
  id: number;
  habitId: number;
  status: RecommendationStatus;
  /** Nhận xét của AI về 7 ngày qua */
  summaryText: string;
  /** Mục tiêu và lịch của thói quen lúc phân tích */
  currentTarget: number;
  currentDays: Weekday[];
  /** Đúng những gì sẽ áp dụng nếu xác nhận */
  suggestedTarget: number;
  suggestedDays: Weekday[];
  suggestedDaysPerWeek: number;
  rationale: string;
  createdAt: string;
  /** null nếu chưa xác nhận hoặc đã từ chối */
  confirmedAt: string | null;
}

export interface ConfirmedRecommendation {
  recommendation: Recommendation;
  /** Thói quen sau khi áp dụng */
  habit: Habit;
}
