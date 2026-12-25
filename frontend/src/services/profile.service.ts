import { api, toApiError } from "@/lib/api";
import type { SuccessEnvelope } from "@/types/api";
import type { Profile, UpdateProfileRequest } from "@/types/profile";

/** GET /profile/me — hồ sơ của người đang đăng nhập. */
export async function getMyProfile(): Promise<Profile> {
  try {
    const res = await api.get<SuccessEnvelope<Profile>>("/profile/me");
    return res.data.data;
  } catch (err) {
    throw toApiError(err);
  }
}

/**
 * PUT /profile/me — ghi đè toàn bộ trường sửa được.
 * Lỗi thường gặp: 400 VALIDATION_ERROR (kèm details[].field), 400 INVALID_TIMEZONE.
 */
export async function updateMyProfile(payload: UpdateProfileRequest): Promise<Profile> {
  try {
    const res = await api.put<SuccessEnvelope<Profile>>("/profile/me", payload);
    return res.data.data;
  } catch (err) {
    throw toApiError(err);
  }
}

/** Lấy phần request từ hồ sơ hiện có rồi thay các trường cần đổi. */
export function toUpdateRequest(
  profile: Profile,
  changes: Partial<UpdateProfileRequest> = {},
): UpdateProfileRequest {
  return {
    displayName: profile.displayName,
    avatarUrl: profile.avatarUrl,
    timezoneIana: profile.timezoneIana,
    reminderEnabled: profile.reminderEnabled,
    reminderHour: profile.reminderHour,
    privacyLevel: profile.privacyLevel,
    ...changes,
  };
}
