// Kiểu dữ liệu nhóm Habits và Categories theo openapi.yaml (Habit, HabitRequest, HabitSchedule, Category)

export type HabitStatus = "ACTIVE" | "PAUSED" | "ARCHIVED";
export type FrequencyType = "DAILY" | "WEEKLY" | "CUSTOM";
export type Weekday = "MON" | "TUE" | "WED" | "THU" | "FRI" | "SAT" | "SUN";

export interface Category {
  id: number;
  name: string;
  slug: string;
  icon: string | null;
  active: boolean;
}

export interface HabitSchedule {
  frequencyType: FrequencyType;
  /** Theo thứ tự thứ Hai → Chủ nhật; DAILY luôn đủ 7 ngày */
  daysOfWeek: Weekday[];
  /** Ngày địa phương, dạng YYYY-MM-DD */
  startDate: string;
  /** null = không giới hạn */
  endDate: string | null;
}

export interface Habit {
  id: number;
  title: string;
  category: Category;
  unit: string;
  targetValue: number;
  status: HabitStatus;
  currentStreak: number;
  bestStreak: number;
  /** Chuỗi sẽ có nếu khôi phục bây giờ; 0 nếu không khôi phục được hoặc đã dùng lượt duy nhất */
  restorableStreak: number;
  schedule: HabitSchedule;
  /** ACTIVE và có lịch hôm nay theo múi giờ người dùng */
  dueToday: boolean;
  /** Đã check-in trong ngày địa phương hôm nay, kể cả chưa đạt mục tiêu */
  checkedInToday: boolean;
  /** Id phiên đang chạy hoặc tạm dừng, null nếu không có */
  activeSessionId: number | null;
  createdAt: string;
  updatedAt: string;
}

/** Body của POST /habits và PUT /habits/{habitId}. */
export interface HabitRequest {
  title: string;
  categoryId: number;
  unit: string;
  targetValue: number;
  schedule: HabitSchedule;
}
