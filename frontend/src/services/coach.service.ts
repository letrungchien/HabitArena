import { api, toApiError } from "@/lib/api";
import type { SuccessEnvelope } from "@/types/api";
import type { ConfirmedRecommendation, Recommendation } from "@/types/coach";

export const RECOMMENDATION_PAGE_SIZE = 10;

export interface RecommendationPage {
  items: Recommendation[];
  hasMore: boolean;
}

/**
 * POST /ai-coach/habits/{habitId}/analyze — chờ AI tối đa khoảng 10 giây.
 * Lỗi: 400 INSUFFICIENT_HISTORY, 422 AI_RESPONSE_INVALID, 429 AI_DAILY_LIMIT_REACHED, 503 AI_PROVIDER_UNAVAILABLE.
 */
export async function analyzeHabit(habitId: number): Promise<Recommendation> {
  try {
    const res = await api.post<SuccessEnvelope<Recommendation>>(`/ai-coach/habits/${habitId}/analyze`);
    return res.data.data;
  } catch (err) {
    throw toApiError(err);
  }
}

/** GET /ai-coach/recommendations — đề xuất của tôi, mới nhất trước. */
export async function getRecommendations(page: number): Promise<RecommendationPage> {
  try {
    const res = await api.get<SuccessEnvelope<Recommendation[]>>("/ai-coach/recommendations", {
      params: { page, size: RECOMMENDATION_PAGE_SIZE },
    });
    return { items: res.data.data, hasMore: page + 1 < Number(res.data.meta?.totalPages ?? 0) };
  } catch (err) {
    throw toApiError(err);
  }
}

/** Đề xuất mới nhất của một thói quen, null nếu chưa phân tích lần nào. */
export async function getLatestRecommendation(habitId: number): Promise<Recommendation | null> {
  try {
    const res = await api.get<SuccessEnvelope<Recommendation[]>>("/ai-coach/recommendations", {
      params: { habitId, size: 1 },
    });
    return res.data.data[0] ?? null;
  } catch (err) {
    throw toApiError(err);
  }
}

/** POST .../confirm — đổi mục tiêu và lịch. 409 RECOMMENDATION_OUTDATED, STREAK_WOULD_BREAK, HABIT_ARCHIVED... */
export async function confirmRecommendation(id: number): Promise<ConfirmedRecommendation> {
  try {
    const res = await api.post<SuccessEnvelope<ConfirmedRecommendation>>(`/ai-coach/recommendations/${id}/confirm`);
    return res.data.data;
  } catch (err) {
    throw toApiError(err);
  }
}

/** POST .../reject — thói quen giữ nguyên. */
export async function rejectRecommendation(id: number): Promise<Recommendation> {
  try {
    const res = await api.post<SuccessEnvelope<Recommendation>>(`/ai-coach/recommendations/${id}/reject`);
    return res.data.data;
  } catch (err) {
    throw toApiError(err);
  }
}
