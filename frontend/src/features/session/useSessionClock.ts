"use client";

import { useEffect, useState } from "react";
import type { Session } from "@/types/session";

/** Phiên kèm mốc đồng hồ trình duyệt lúc nhận, để đếm tiếp từ elapsedSec của server. */
export interface ReceivedSession {
  session: Session;
  receivedAt: number;
}

export function receive(session: Session): ReceivedSession {
  return { session, receivedAt: performance.now() };
}

function elapsedOf({ session, receivedAt }: ReceivedSession): number {
  if (session.status !== "RUNNING") return session.elapsedSec;
  return session.elapsedSec + Math.max(0, Math.floor((performance.now() - receivedAt) / 1000));
}

/** Số giây đã tập trung, tự cập nhật khi phiên đang chạy. Chỉ để hiển thị: server luôn là nguồn chuẩn. */
export function useElapsed(received: ReceivedSession | null): number {
  const [, tick] = useState(0);
  const running = received?.session.status === "RUNNING";
  useEffect(() => {
    if (!running) return;
    const id = setInterval(() => tick((n) => n + 1), 250);
    return () => clearInterval(id);
  }, [running]);
  return received ? elapsedOf(received) : 0;
}
