import { useCallback, useEffect, useRef, useState } from "react";
import { toApiError, type ApiError } from "@/lib/api";
import { onResync, subscribeActivity, subscribeLeaderboard } from "@/lib/realtime";
import { getLeaderboard } from "@/services/leaderboard.service";
import type { LeaderboardEntry } from "@/types/leaderboard";
import type { MemberCheckedIn } from "@/types/realtime";

const CHANGE_VISIBLE_MS = 8_000;
const MAX_ACTIVITIES = 8;

export interface Board {
  entries: LeaderboardEntry[];
  me: LeaderboardEntry | null;
  /** Thời điểm server đọc dữ liệu (ms), để bản cũ tới muộn không ghi đè bản mới */
  asOf: number;
}

/** Thay đổi so với bản trước, hiện vài giây rồi ẩn. */
export interface BoardChange {
  /** userId → số hạng tăng (dương) hoặc giảm (âm) */
  moves: Record<number, number>;
  gain: { userId: number; xp: number } | null;
}

/** Bảng xếp hạng của một thử thách: đọc qua REST rồi tự cập nhật qua WebSocket (US-09.1, TC-12). */
export function useLeaderboard(challengeId: number, myUserId: number | null, onDenied: () => void) {
  const [board, setBoard] = useState<Board | null>(null);
  const [change, setChange] = useState<BoardChange | null>(null);
  const [activities, setActivities] = useState<MemberCheckedIn[]>([]);
  const [error, setError] = useState<ApiError | null>(null);
  const current = useRef<Board | null>(null);

  const apply = useCallback((next: Board, gain: BoardChange["gain"]) => {
    const prev = current.current;
    if (prev && next.asOf < prev.asOf) return;
    current.current = next;
    setBoard(next);
    setError(null);
    if (!prev) return;
    const moves: BoardChange["moves"] = {};
    for (const { userId, rank } of next.entries) {
      const before = prev.entries.find((e) => e.userId === userId)?.rank;
      if (before !== undefined && before !== rank) moves[userId] = before - rank;
    }
    if (gain || Object.keys(moves).length > 0) setChange({ moves, gain });
  }, []);

  const load = useCallback(async () => {
    try {
      const { entries, me, generatedAtUtc } = await getLeaderboard(challengeId);
      apply({ entries, me, asOf: Date.parse(generatedAtUtc) }, null);
    } catch (err) {
      setError(toApiError(err));
    }
  }, [challengeId, apply]);

  useEffect(() => {
    const stops = [
      subscribeLeaderboard(
        challengeId,
        ({ data, occurredAtUtc }) => {
          const me = data.top.find((e) => e.userId === myUserId);
          const prev = current.current;
          if (prev) {
            apply(
              { entries: data.top, me: me ?? prev.me, asOf: Date.parse(occurredAtUtc) },
              { userId: data.changedUserId, xp: data.deltaXp },
            );
          }
          // Message chỉ có 20 dòng đầu: tôi ở ngoài thì phải hỏi lại hạng của mình
          if (!prev || !me) void load();
        },
        onDenied,
      ),
      subscribeActivity(
        challengeId,
        (message) => setActivities((prev) => [message, ...prev].slice(0, MAX_ACTIVITIES)),
        onDenied,
      ),
      onResync(() => void load()),
    ];
    void load();
    return () => stops.forEach((stop) => stop());
  }, [challengeId, myUserId, load, apply, onDenied]);

  useEffect(() => {
    if (!change) return;
    const timer = setTimeout(() => setChange(null), CHANGE_VISIBLE_MS);
    return () => clearTimeout(timer);
  }, [change]);

  return { board, change, activities, error, reload: load };
}
