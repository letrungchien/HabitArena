// Kiểu dữ liệu nhóm Challenges theo openapi.yaml (Challenge, Participant và các request)

export type ChallengeStatus = "UPCOMING" | "ACTIVE" | "COMPLETED" | "CANCELLED";
export type ParticipantRole = "HOST" | "MEMBER";
export type ParticipantStatus = "ACTIVE" | "LEFT";

export interface Challenge {
  id: number;
  hostUserId: number;
  hostDisplayName: string;
  title: string;
  description: string | null;
  /** Chỉ chủ thử thách thấy, null với người khác */
  inviteCode: string | null;
  targetRule: string;
  /** Ngày địa phương, dạng YYYY-MM-DD, tính theo múi giờ của chủ thử thách */
  startDate: string;
  endDate: string;
  status: ChallengeStatus;
  /** Số người đang tham gia, gồm cả chủ thử thách */
  participantCount: number;
  myRole: ParticipantRole | null;
  myLinkedHabitId: number | null;
  createdAt: string;
}

export interface Participant {
  userId: number;
  displayName: string;
  avatarUrl: string | null;
  roleInChallenge: ParticipantRole;
  status: ParticipantStatus;
  /** Chỉ chính người đó và chủ thử thách thấy, null với người khác */
  linkedHabitId: number | null;
  joinedAt: string;
  leftAt: string | null;
  totalXp: number;
  /** Số ngày có check-in được cộng XP trong thử thách */
  checkInDays: number;
}

/** Body của PUT /challenges/{challengeId}. */
export interface UpdateChallengeRequest {
  title: string;
  description: string | null;
  targetRule: string;
  startDate: string;
  endDate: string;
}

/** Body của POST /challenges. */
export interface CreateChallengeRequest extends UpdateChallengeRequest {
  /** Thói quen để tính XP cho chính chủ thử thách, có thể bỏ trống */
  linkedHabitId: number | null;
}

/** Body của POST /challenges/join. */
export interface JoinChallengeRequest {
  inviteCode: string;
  linkedHabitId: number;
}
