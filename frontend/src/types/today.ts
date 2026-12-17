// Kiểu dữ liệu cho màn hình Hôm nay (T031).
// Bám theo schema Habit trong openapi.yaml; các trường chưa có trong API được ghi chú rõ.

/** Tên icon thói quen; API thật lấy từ Category.icon (ví dụ "book-open"). */
export type HabitIconName = "run" | "water" | "meditate" | "book" | "language" | "dumbbell" | "default";

/** Màu nền ô icon, chọn theo danh mục. */
export type HabitTone = "emerald" | "sky" | "indigo" | "rose" | "amber";

export interface TodayHabit {
  id: number;
  title: string;
  unit: string;
  targetValue: number;
  /**
   * Lượng đã làm hôm nay. Chưa có trong schema Habit: sau này lấy từ phiên đang mở
   * (accumulated) hoặc achievedValue của check-in hôm nay.
   */
  currentValue: number;
  currentStreak: number;
  checkedInToday: boolean;
  /** Thói quen đo bằng thời gian → có nút "Bắt đầu phiên" tập trung */
  sessionBased: boolean;
  icon: HabitIconName;
  tone: HabitTone;
}

export interface TodayStats {
  /** Chuỗi dài nhất đang giữ trong các thói quen */
  bestStreak: number;
  /** true nếu chuỗi đó cũng là kỷ lục cá nhân */
  bestStreakIsRecord: boolean;
  weeklyXp: number;
  /** % thay đổi so với tuần trước, ví dụ 18 = +18% */
  weeklyXpChangePct: number;
  /** Tỷ lệ hoàn thành 7 ngày, 0..1 */
  completionRate7d: number;
  /** Số ngày đạt đủ trong 7 ngày gần nhất */
  completedDays7d: number;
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
  habitId: number;
  habitTitle: string;
  /** Khung giờ hay hoàn thành nhất, dạng "21:00" */
  windowStart: string;
  windowEnd: string;
  focusMinutes: number;
}

export interface TodayOverview {
  stats: TodayStats;
  level: LevelProgress;
  habits: TodayHabit[];
  challenges: ActiveChallenge[];
  coachTip: CoachTip | null;
  unreadNotifications: number;
}

/** Kết quả check-in, khớp phần cần dùng của POST /habits/{habitId}/check-ins. */
export interface CheckInResult {
  habitId: number;
  currentStreak: number;
  /** baseXp + streakBonusXp (xem sự kiện CheckInCompleted) */
  xpGained: number;
}
