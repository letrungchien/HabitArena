import { useSyncExternalStore } from "react";
import { getRealtimeStatus, onRealtimeStatusChange, type RealtimeStatus } from "@/lib/realtime";

/** Trạng thái kết nối WebSocket dùng chung của ứng dụng. */
export function useRealtimeStatus(): RealtimeStatus {
  return useSyncExternalStore(onRealtimeStatusChange, getRealtimeStatus, () => "offline");
}
