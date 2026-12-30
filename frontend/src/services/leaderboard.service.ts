import { api, toApiError } from "@/lib/api";
import type { SuccessEnvelope } from "@/types/api";
import type { Leaderboard } from "@/types/leaderboard";

/** Bằng số dòng server đẩy qua WebSocket (API contract phần II mục 1.3), để hai nguồn thay thế được cho nhau. */
export const LEADERBOARD_SIZE = 20;

/** GET /challenges/{id}/leaderboard. Lỗi thường gặp: 403 NOT_CHALLENGE_MEMBER, 404 RESOURCE_NOT_FOUND. */
export async function getLeaderboard(challengeId: number): Promise<Leaderboard> {
  try {
    const res = await api.get<SuccessEnvelope<Leaderboard>>(`/challenges/${challengeId}/leaderboard`, {
      params: { limit: LEADERBOARD_SIZE },
    });
    return res.data.data;
  } catch (err) {
    throw toApiError(err);
  }
}
