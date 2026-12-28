import { api, toApiError } from "@/lib/api";
import type { SuccessEnvelope } from "@/types/api";
import type { CheckIn, CheckInResult, HabitProgress, ProgressDays } from "@/types/check-in";

/** Check-in 1 chạm: đạt đúng mục tiêu, ngày do server tính. Đã check-in rồi thì 409 CHECKIN_ALREADY_EXISTS. */
export async function checkInToday(habitId: number): Promise<CheckInResult> {
  try {
    const res = await api.post<SuccessEnvelope<CheckInResult>>(`/habits/${habitId}/check-ins`);
    return res.data.data;
  } catch (err) {
    throw toApiError(err);
  }
}

/** Các check-in gần nhất trong 30 ngày qua, mới nhất trước. */
export async function getRecentCheckIns(habitId: number, size: number): Promise<CheckIn[]> {
  try {
    const res = await api.get<SuccessEnvelope<CheckIn[]>>(`/habits/${habitId}/check-ins`, { params: { size } });
    return res.data.data;
  } catch (err) {
    throw toApiError(err);
  }
}

export async function getHabitProgress(habitId: number, days: ProgressDays): Promise<HabitProgress> {
  try {
    const res = await api.get<SuccessEnvelope<HabitProgress>>(`/habits/${habitId}/progress`, { params: { days } });
    return res.data.data;
  } catch (err) {
    throw toApiError(err);
  }
}
