import { api, toApiError } from "@/lib/api";
import type { SuccessEnvelope } from "@/types/api";
import type { FinishSessionRequest, FinishSessionResult, Session } from "@/types/session";

async function post<T>(url: string, body?: unknown): Promise<T> {
  try {
    const res = await api.post<SuccessEnvelope<T>>(url, body);
    return res.data.data;
  } catch (err) {
    throw toApiError(err);
  }
}

/** Phiên đang mở của thói quen, null nếu không có (server trả 204). */
export async function getActiveSession(habitId: number): Promise<Session | null> {
  try {
    const res = await api.get<SuccessEnvelope<Session>>(`/habits/${habitId}/sessions/active`);
    return res.status === 204 ? null : res.data.data;
  } catch (err) {
    throw toApiError(err);
  }
}

/** Lỗi thường gặp: 409 SESSION_CONFLICT (đang có phiên mở), 409 HABIT_NOT_ACTIVE. */
export function startSession(habitId: number): Promise<Session> {
  return post(`/habits/${habitId}/sessions/start`);
}

export function pauseSession(sessionId: number): Promise<Session> {
  return post(`/sessions/${sessionId}/pause`);
}

export function resumeSession(sessionId: number): Promise<Session> {
  return post(`/sessions/${sessionId}/resume`);
}

/** Không check-in được thì phiên vẫn hoàn thành, xem checkInSkippedReason. */
export function finishSession(sessionId: number, body: FinishSessionRequest): Promise<FinishSessionResult> {
  return post(`/sessions/${sessionId}/finish`, body);
}

export function cancelSession(sessionId: number): Promise<Session> {
  return post(`/sessions/${sessionId}/cancel`);
}
