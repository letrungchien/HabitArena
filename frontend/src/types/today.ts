// Kiểu dữ liệu cho màn hình Hôm nay (T031, T043), ghép từ Habit và HabitProgress trong today.service.ts.

/** Màu nền ô icon, chọn theo danh mục. */
export type HabitTone = "emerald" | "sky" | "indigo" | "rose" | "amber";

export interface TodayHabit {
  id: number;
  title: string;
  unit: string;
  targetValue: number;
  /** Giá trị của check-in hôm nay, 0 nếu chưa check-in */
  currentValue: number;
  currentStreak: number;
  /** Chuỗi sẽ có nếu khôi phục bây giờ, 0 nếu không khôi phục được */
  restorableStreak: number;
  checkedInToday: boolean;
  /** Check-in hôm nay đã đạt mục tiêu */
  completedToday: boolean;
  /** Thói quen đo bằng thời gian → có nút "Bắt đầu phiên" tập trung */
  sessionBased: boolean;
  activeSessionId: number | null;
  /** Tên icon trong TodayIcons */
  icon: string;
  tone: HabitTone;
}

export interface TodayStats {
  /** Chuỗi dài nhất đang giữ trong các thói quen */
  bestStreak: number;
  /** true nếu chuỗi đó cũng là kỷ lục cá nhân */
  bestStreakIsRecord: boolean;
  /** Tỷ lệ hoàn thành 7 ngày, 0..1 */
  completionRate7d: number;
  /** Số ngày hoàn thành mọi thói quen đến lịch trong 7 ngày gần nhất */
  completedDays7d: number;
}

export interface WeeklyXp {
  amount: number;
  /** % thay đổi so với tuần trước, ví dụ 18 = +18% */
  changePct: number;
}

export interface LevelProgress {
  level: number;
  totalXp: number;
  /** Tổng XP tại đầu cấp hiện tại */
  levelStartXp: number;
  /** Tổng XP cần để lên cấp tiếp theo */
  nextLevelXp: number;
}

export interface ActiveChallenge {
  id: number;
  name: string;
  icon: "trophy" | "walk" | "book";
  progress: number;
  goal: number;
  /** Dòng phụ, ví dụ "12 người tham gia" hoặc "Tuần này" */
  meta: string;
  rewardXp: number;
  rank: number;
  participants: number;
}

export interface CoachTip {
  habitTitle: string;
  /** Khung giờ hay hoàn thành nhất, dạng "21:00" */
  windowStart: string;
  windowEnd: string;
  focusMinutes: number;
}

export interface TodayOverview {
  stats: TodayStats;
  xp: WeeklyXp;
  level: LevelProgress;
  habits: TodayHabit[];
  challenges: ActiveChallenge[];
  coachTip: CoachTip | null;
}
