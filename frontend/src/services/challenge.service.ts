import { api, toApiError } from "@/lib/api";
import type { SuccessEnvelope } from "@/types/api";
import type {
  Challenge,
  CreateChallengeRequest,
  JoinChallengeRequest,
  Participant,
  UpdateChallengeRequest,
} from "@/types/challenge";

const PAGE_SIZE = 100;

/** GET /challenges — mọi thử thách tôi tạo hoặc đang tham gia, mới nhất trước. */
export async function getMyChallenges(): Promise<Challenge[]> {
  try {
    const all: Challenge[] = [];
    for (let page = 0; ; page++) {
      const res = await api.get<SuccessEnvelope<Challenge[]>>("/challenges", {
        params: { scope: "all", page, size: PAGE_SIZE },
      });
      all.push(...res.data.data);
      if (res.data.data.length < PAGE_SIZE) return all;
    }
  } catch (err) {
    throw toApiError(err);
  }
}

/** GET /challenges/{id}. Lỗi thường gặp: 403 NOT_CHALLENGE_MEMBER, 404 RESOURCE_NOT_FOUND. */
export async function getChallenge(challengeId: number): Promise<Challenge> {
  try {
    const res = await api.get<SuccessEnvelope<Challenge>>(`/challenges/${challengeId}`);
    return res.data.data;
  } catch (err) {
    throw toApiError(err);
  }
}

/** GET /challenges/{id}/participants — những người đang tham gia, chủ thử thách đứng đầu. */
export async function getParticipants(challengeId: number): Promise<Participant[]> {
  try {
    const res = await api.get<SuccessEnvelope<Participant[]>>(`/challenges/${challengeId}/participants`, {
      params: { status: "ACTIVE" },
    });
    return res.data.data;
  } catch (err) {
    throw toApiError(err);
  }
}

/** POST /challenges. Lỗi thường gặp: 409 ACTIVE_CHALLENGE_LIMIT_REACHED, 400 INVALID_LINKED_HABIT. */
export async function createChallenge(payload: CreateChallengeRequest): Promise<Challenge> {
  try {
    const res = await api.post<SuccessEnvelope<Challenge>>("/challenges", payload);
    return res.data.data;
  } catch (err) {
    throw toApiError(err);
  }
}

/** PUT /challenges/{id} — chỉ chủ thử thách. Đã kết thúc hoặc bị hủy trả 409 CHALLENGE_CLOSED. */
export async function updateChallenge(challengeId: number, payload: UpdateChallengeRequest): Promise<Challenge> {
  try {
    const res = await api.put<SuccessEnvelope<Challenge>>(`/challenges/${challengeId}`, payload);
    return res.data.data;
  } catch (err) {
    throw toApiError(err);
  }
}

/** POST /challenges/{id}/cancel — không hoàn tác được. */
export async function cancelChallenge(challengeId: number): Promise<Challenge> {
  try {
    const res = await api.post<SuccessEnvelope<Challenge>>(`/challenges/${challengeId}/cancel`);
    return res.data.data;
  } catch (err) {
    throw toApiError(err);
  }
}

/** POST /challenges/{id}/invite-code — tạo mã mới, mã cũ hết hiệu lực ngay. */
export async function regenerateInviteCode(challengeId: number): Promise<Challenge> {
  try {
    const res = await api.post<SuccessEnvelope<Challenge>>(`/challenges/${challengeId}/invite-code`);
    return res.data.data;
  } catch (err) {
    throw toApiError(err);
  }
}

/** POST /challenges/join. Lỗi: 404 INVITE_CODE_NOT_FOUND, 409 ALREADY_JOINED_CHALLENGE hoặc CHALLENGE_CLOSED. */
export async function joinChallenge(payload: JoinChallengeRequest): Promise<Challenge> {
  try {
    const res = await api.post<SuccessEnvelope<Challenge>>("/challenges/join", payload);
    return res.data.data;
  } catch (err) {
    throw toApiError(err);
  }
}

/** POST /challenges/{id}/leave. Chủ thử thách nhận 409 HOST_CANNOT_LEAVE. */
export async function leaveChallenge(challengeId: number): Promise<void> {
  try {
    await api.post(`/challenges/${challengeId}/leave`);
  } catch (err) {
    throw toApiError(err);
  }
}

/** PATCH /challenges/{id}/participants/me — XP đã có được giữ, check-in sau tính theo thói quen mới. */
export async function changeLinkedHabit(challengeId: number, linkedHabitId: number): Promise<Participant> {
  try {
    const res = await api.patch<SuccessEnvelope<Participant>>(`/challenges/${challengeId}/participants/me`, {
      linkedHabitId,
    });
    return res.data.data;
  } catch (err) {
    throw toApiError(err);
  }
}
