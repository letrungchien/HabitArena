// Kiểu dữ liệu nhóm Check-ins theo openapi.yaml (CheckIn, CheckInResult, HabitProgress)

export interface CheckIn {
  id: number;
  habitId: number;
  sessionId: number | null;
  /** Ngày địa phương YYYY-MM-DD, do server tính */
  localDate: string;
  achievedValue: number;
  /** Đạt mục tiêu tại lúc check-in */
  completed: boolean;
  checkedInAtUtc: string;
  note: string | null;
}

export interface CheckInResult extends CheckIn {
  currentStreak: number;
  bestStreak: number;
  completionRate7d: number;
}

export interface DailyProgress {
  localDate: string;
  /** Ngày có trong lịch lặp */
  due: boolean;
  completed: boolean;
  /** null nếu ngày đó không check-in */
  achievedValue: number | null;
}

export type ProgressDays = 7 | 30 | 90;

export interface HabitProgress {
  habitId: number;
  currentStreak: number;
  bestStreak: number;
  completionRate7d: number;
  completionRate30d: number;
  totalAchievedValue: number;
  /** Cũ nhất trước, phần tử cuối là hôm nay */
  days: DailyProgress[];
}
