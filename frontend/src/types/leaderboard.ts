// Kiểu dữ liệu nhóm Leaderboard theo openapi.yaml

export interface LeaderboardEntry {
  /** Bằng điểm thì cùng hạng, ví dụ 1, 1, 3 */
  rank: number;
  userId: number;
  displayName: string;
  avatarUrl: string | null;
  totalXp: number;
  /** null khi chưa có check-in nào được tính */
  currentStreak: number | null;
}

export interface Leaderboard {
  challengeId: number;
  source: "REDIS" | "MYSQL_FALLBACK";
  entries: LeaderboardEntry[];
  /** Dòng của người đang xem, kể cả ngoài top. null nếu đã rời thử thách */
  me: LeaderboardEntry | null;
  generatedAtUtc: string;
}
