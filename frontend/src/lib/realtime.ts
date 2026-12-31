import { Client, ReconnectionTimeMode, type IFrame } from "@stomp/stompjs";
import axios from "axios";
import { renewAccessToken } from "@/lib/api";
import { getAccessToken } from "@/lib/token-storage";
import type { LeaderboardUpdated, MemberCheckedIn, NotificationCreated } from "@/types/realtime";

/**
 * Kết nối WebSocket dùng chung cho cả ứng dụng (API contract phần II mục 1).
 * - Mất kết nối thì tự thử lại sau 2s, 4s, 8s, 16s rồi mỗi 30s, và subscribe lại mọi kênh.
 * - Message bị lỡ trong lúc mất kết nối không được gửi lại: dùng onResync để đọc lại qua REST.
 */
const WS_URL = process.env.NEXT_PUBLIC_WS_URL ?? "ws://localhost:8080/ws";

/** offline: chưa bật hoặc đã đăng xuất. */
export type RealtimeStatus = "offline" | "connecting" | "live" | "reconnecting";

interface Subscription {
  destination: string;
  onMessage: (message: unknown) => void;
  onDenied?: () => void;
}

const subscriptions = new Map<string, Subscription>();
const statusListeners = new Set<() => void>();
const resyncListeners = new Set<() => void>();

let status: RealtimeStatus = "offline";
let nextId = 1;
let tokenRejected = false;
let mayHaveMissedMessages = false;

const client = new Client({
  brokerURL: WS_URL,
  heartbeatIncoming: 10_000,
  heartbeatOutgoing: 10_000,
  connectionTimeout: 10_000,
  reconnectDelay: 2_000,
  maxReconnectDelay: 30_000,
  reconnectTimeMode: ReconnectionTimeMode.EXPONENTIAL,
  beforeConnect: prepareToken,
  onConnect: () => {
    setStatus("live");
    subscriptions.forEach((_, id) => sendSubscribe(id));
    if (mayHaveMissedMessages) {
      mayHaveMissedMessages = false;
      resyncListeners.forEach((listener) => listener());
    }
  },
  onStompError: handleError,
  onWebSocketClose: () => {
    mayHaveMissedMessages = true;
    setStatus(client.active ? "reconnecting" : "offline");
  },
});

/** Mỗi lần kết nối đều lấy token mới nhất. Token vừa bị từ chối thì refresh trước. */
async function prepareToken(): Promise<void> {
  if (tokenRejected) {
    try {
      await renewAccessToken();
      tokenRejected = false;
    } catch (error) {
      // Mất mạng thì lần thử sau refresh lại. Server từ chối nghĩa là phiên đã hết: dừng, để REST đưa về /login
      if (!axios.isAxiosError(error) || error.response) {
        disconnectRealtime();
        return;
      }
    }
  }
  client.connectHeaders = { Authorization: `Bearer ${getAccessToken() ?? ""}` };
}

/** Server luôn đóng kết nối sau frame ERROR, client tự nối lại. */
function handleError(frame: IFrame): void {
  const code = frame.headers["message"];
  if (code === "TOKEN_EXPIRED" || code === "UNAUTHORIZED") {
    tokenRejected = true;
    return;
  }
  // Kênh bị từ chối phải bỏ đi, nếu không lần nối lại nào cũng lỗi và kéo sập cả các kênh khác
  const id = frame.headers["receipt-id"];
  const denied = subscriptions.get(id);
  if (denied && (code === "NOT_CHALLENGE_MEMBER" || code === "FORBIDDEN")) {
    subscriptions.delete(id);
    denied.onDenied?.();
  }
}

function sendSubscribe(id: string): void {
  const subscription = subscriptions.get(id);
  if (!subscription) return;
  // Frame ERROR trả lại giá trị receipt, nhờ đó biết kênh nào bị từ chối
  client.subscribe(
    subscription.destination,
    (message) => subscription.onMessage(JSON.parse(message.body)),
    { id, receipt: id },
  );
}

function subscribe(
  destination: string,
  onMessage: (message: unknown) => void,
  onDenied?: () => void,
): () => void {
  const id = `sub-${nextId++}`;
  subscriptions.set(id, { destination, onMessage, onDenied });
  if (client.connected) sendSubscribe(id);
  return () => {
    if (subscriptions.delete(id) && client.connected) client.unsubscribe(id);
  };
}

function setStatus(next: RealtimeStatus): void {
  if (status === next) return;
  status = next;
  statusListeners.forEach((listener) => listener());
}

/** Gọi sau khi đăng nhập. Gọi lại khi đang kết nối thì không làm gì. */
export function connectRealtime(): void {
  if (client.active) return;
  tokenRejected = false;
  mayHaveMissedMessages = false;
  setStatus("connecting");
  client.activate();
}

/** Gọi khi đăng xuất. */
export function disconnectRealtime(): void {
  setStatus("offline");
  void client.deactivate();
}

export function getRealtimeStatus(): RealtimeStatus {
  return status;
}

/** Dùng được với useSyncExternalStore. Trả về hàm huỷ. */
export function onRealtimeStatusChange(listener: () => void): () => void {
  statusListeners.add(listener);
  return () => statusListeners.delete(listener);
}

/** Đã nối lại sau khi mất kết nối: cần đọc lại bảng xếp hạng và thông báo qua REST. Trả về hàm huỷ. */
export function onResync(listener: () => void): () => void {
  resyncListeners.add(listener);
  return () => resyncListeners.delete(listener);
}

/** onDenied được gọi khi người dùng không còn là thành viên của thử thách. */
export function subscribeLeaderboard(
  challengeId: number,
  onMessage: (message: LeaderboardUpdated) => void,
  onDenied?: () => void,
): () => void {
  return subscribe(
    `/topic/challenges/${challengeId}/leaderboard`,
    (message) => onMessage(message as LeaderboardUpdated),
    onDenied,
  );
}

export function subscribeActivity(
  challengeId: number,
  onMessage: (message: MemberCheckedIn) => void,
  onDenied?: () => void,
): () => void {
  return subscribe(
    `/topic/challenges/${challengeId}/activity`,
    (message) => onMessage(message as MemberCheckedIn),
    onDenied,
  );
}

export function subscribeNotifications(onMessage: (message: NotificationCreated) => void): () => void {
  return subscribe("/user/queue/notifications", (message) => onMessage(message as NotificationCreated));
}
