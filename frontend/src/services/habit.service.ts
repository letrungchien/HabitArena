import { api, toApiError } from "@/lib/api";
import type { SuccessEnvelope } from "@/types/api";
import type { Category, Habit, HabitRequest, HabitStatus } from "@/types/habit";

const ALL_STATUSES: HabitStatus[] = ["ACTIVE", "PAUSED", "ARCHIVED"];

/** GET /habits — mọi thói quen của tôi, gồm cả đã lưu trữ (server mặc định ẩn ARCHIVED). */
export async function getAllHabits(): Promise<Habit[]> {
  try {
    const res = await api.get<SuccessEnvelope<Habit[]>>("/habits", {
      params: { status: ALL_STATUSES.join(",") },
    });
    return res.data.data;
  } catch (err) {
    throw toApiError(err);
  }
}

/** GET /categories — danh mục đang hoạt động. */
export async function getCategories(): Promise<Category[]> {
  try {
    const res = await api.get<SuccessEnvelope<Category[]>>("/categories");
    return res.data.data;
  } catch (err) {
    throw toApiError(err);
  }
}

/** POST /habits. Lỗi thường gặp: 400 VALIDATION_ERROR, 400 CATEGORY_NOT_AVAILABLE. */
export async function createHabit(payload: HabitRequest): Promise<Habit> {
  try {
    const res = await api.post<SuccessEnvelope<Habit>>("/habits", payload);
    return res.data.data;
  } catch (err) {
    throw toApiError(err);
  }
}

/** PUT /habits/{habitId} — ghi đè toàn bộ. Thói quen đã lưu trữ trả 409 HABIT_ARCHIVED. */
export async function updateHabit(habitId: number, payload: HabitRequest): Promise<Habit> {
  try {
    const res = await api.put<SuccessEnvelope<Habit>>(`/habits/${habitId}`, payload);
    return res.data.data;
  } catch (err) {
    throw toApiError(err);
  }
}

/** PATCH /habits/{habitId}/status — ARCHIVED là trạng thái cuối, không chuyển ngược lại được. */
export async function changeHabitStatus(habitId: number, status: HabitStatus): Promise<Habit> {
  try {
    const res = await api.patch<SuccessEnvelope<Habit>>(`/habits/${habitId}/status`, { status });
    return res.data.data;
  } catch (err) {
    throw toApiError(err);
  }
}

/** POST /habits/{habitId}/streak/restore — mỗi thói quen một lần. 409 STREAK_RESTORE_USED, STREAK_NOT_RESTORABLE. */
export async function restoreStreak(habitId: number): Promise<Habit> {
  try {
    const res = await api.post<SuccessEnvelope<Habit>>(`/habits/${habitId}/streak/restore`);
    return res.data.data;
  } catch (err) {
    throw toApiError(err);
  }
}
