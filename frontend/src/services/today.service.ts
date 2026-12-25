import { MOCK_TODAY_OVERVIEW } from "@/features/today/mock-data";
import type { CheckInResult, TodayHabit, TodayOverview } from "@/types/today";

/**
 * Dữ liệu màn Hôm nay (T031).
 *
 * TẠM THỜI dùng dữ liệu mẫu vì habit-service / challenge-service chưa có API.
 * Khi có API, thay phần thân hàm, giữ nguyên chữ ký:
 *  - habits:      GET  /habits?todayOnly=true
 *  - streak/tỷ lệ: GET  /habits/{habitId}/progress
 *  - thử thách:   GET  /challenges (đang tham gia) + bảng xếp hạng
 *  - chuông:      GET  /notifications/unread-count
 *  - check-in:    POST /habits/{habitId}/check-ins
 */

const MOCK_DELAY_MS = 350;

function wait(ms: number) {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

/** Tổng hợp mọi thứ màn Hôm nay cần trong một lần gọi. */
export async function getTodayOverview(): Promise<TodayOverview> {
  await wait(MOCK_DELAY_MS);
  // Trả bản sao để component sửa state không làm hỏng dữ liệu mẫu
  return structuredClone(MOCK_TODAY_OVERVIEW);
}

/**
 * Check-in 1 chạm hôm nay. XP theo quy tắc trong sự kiện CheckInCompleted:
 * baseXp = 20 nếu đạt mục tiêu (10 nếu chưa) + streakBonusXp = min(currentStreak, 10).
 */
export async function checkInToday(habit: TodayHabit): Promise<CheckInResult> {
  await wait(MOCK_DELAY_MS);
  const currentStreak = habit.currentStreak + 1;
  return {
    habitId: habit.id,
    currentStreak,
    xpGained: 20 + Math.min(currentStreak, 10),
  };
}
