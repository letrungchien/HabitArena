// Kiểu dữ liệu nhóm Profile theo openapi.yaml (Profile, UpdateProfileRequest)
import type { RoleName } from "@/types/auth";

export type PrivacyLevel = "PUBLIC" | "FRIENDS" | "PRIVATE";

export interface Profile {
  userId: number;
  email: string;
  role: RoleName;
  displayName: string;
  avatarUrl: string | null;
  /** Múi giờ IANA, ví dụ Asia/Ho_Chi_Minh */
  timezoneIana: string;
  reminderEnabled: boolean;
  /** Giờ nhắc theo giờ địa phương, 0..23 */
  reminderHour: number;
  privacyLevel: PrivacyLevel;
  updatedAt: string;
}

/** PUT /profile/me ghi đè toàn bộ: luôn gửi đủ các trường. */
export interface UpdateProfileRequest {
  displayName: string;
  avatarUrl: string | null;
  timezoneIana: string;
  reminderEnabled: boolean;
  reminderHour: number;
  privacyLevel: PrivacyLevel;
}
