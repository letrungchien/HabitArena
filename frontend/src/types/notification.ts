// Kiểu dữ liệu nhóm Notifications theo openapi.yaml

export type NotificationType =
  | "STREAK_AT_RISK"
  | "CHALLENGE_CHECKIN"
  | "LEADERBOARD_RANK_UP"
  | "SYSTEM";

export interface Notification {
  id: number;
  type: NotificationType;
  /** Thói quen (STREAK_AT_RISK), check-in (CHALLENGE_CHECKIN) hoặc thử thách (LEADERBOARD_RANK_UP) */
  refId: number;
  /** YYYY-MM-DD */
  localDate: string;
  title: string;
  message: string;
  read: boolean;
  createdAt: string;
}
