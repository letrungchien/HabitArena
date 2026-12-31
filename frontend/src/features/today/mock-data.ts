import type { ActiveChallenge, CoachTip, LevelProgress, WeeklyXp } from "@/types/today";

/**
 * DỮ LIỆU MẪU cho phần chưa có API: XP và cấp độ, thử thách (challenge-service), gợi ý AI Coach.
 * Giao diện gắn nhãn "Mẫu". Khi có API thật: sửa today.service.ts rồi xoá phần tương ứng ở đây.
 */
export const SAMPLE_XP: WeeklyXp = { amount: 320, changePct: 18 };

export const SAMPLE_LEVEL: LevelProgress = { level: 7, totalXp: 1240, levelStartXp: 1000, nextLevelXp: 1500 };

export const SAMPLE_CHALLENGES: ActiveChallenge[] = [
  {
    id: 101,
    name: "30 ngày dậy sớm 6h",
    icon: "trophy",
    progress: 18,
    goal: 30,
    meta: "12 người tham gia",
    rewardXp: 500,
    rank: 3,
    participants: 12,
  },
  {
    id: 102,
    name: "10.000 bước mỗi ngày",
    icon: "walk",
    progress: 5,
    goal: 7,
    meta: "Tuần này",
    rewardXp: 250,
    rank: 1,
    participants: 6,
  },
];

export const SAMPLE_COACH_TIP: CoachTip = {
  habitTitle: "Đọc sách",
  windowStart: "21:00",
  windowEnd: "21:30",
  focusMinutes: 15,
};
