import type { Notification } from "@/types/notification";

// Message server đẩy qua WebSocket (API contract phần II mục 1.3)

interface RealtimeMessage<Type extends string, Data> {
  type: Type;
  version: number;
  occurredAtUtc: string;
  data: Data;
}

export interface LeaderboardEntry {
  rank: number;
  userId: number;
  displayName: string;
  avatarUrl: string | null;
  totalXp: number;
  currentStreak: number | null;
}

export type LeaderboardUpdated = RealtimeMessage<
  "LEADERBOARD_UPDATED",
  {
    challengeId: number;
    changedUserId: number;
    deltaXp: number;
    /** Tối đa 20 dòng đầu */
    top: LeaderboardEntry[];
  }
>;

export type MemberCheckedIn = RealtimeMessage<
  "MEMBER_CHECKED_IN",
  {
    challengeId: number;
    userId: number;
    displayName: string;
    habitTitle: string;
    localDate: string;
    xpGained: number;
    currentStreak: number;
  }
>;

export type NotificationCreated = RealtimeMessage<"NOTIFICATION_CREATED", Notification>;
