"use client";

import { usePathname } from "next/navigation";
import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from "react";
import { useAuth } from "@/features/auth/AuthProvider";
import { StreakReminderPopup } from "@/features/notifications/components/StreakReminderPopup";
import { connectRealtime, disconnectRealtime, onResync, subscribeNotifications } from "@/lib/realtime";
import { getUnreadCount, markAllNotificationsRead, markNotificationRead } from "@/services/notification.service";
import type { Notification } from "@/types/notification";

const MAX_POPUPS = 3;

interface NotificationContextValue {
  /** Số trên chuông, 0 khi chưa đọc được */
  unreadCount: number;
  /** Ném ApiError khi lỗi */
  markRead: (notificationId: number) => Promise<void>;
  markAllRead: () => Promise<void>;
}

const NotificationContext = createContext<NotificationContextValue | null>(null);

/**
 * Bao quanh các trang sau đăng nhập (T062): giữ kết nối WebSocket, số thông báo chưa đọc và
 * cảnh báo sắp mất chuỗi hiện nổi ở mọi trang. Đăng xuất hoặc đổi tài khoản thì ngắt kết nối cũ.
 */
export function NotificationProvider({ children }: { children: React.ReactNode }) {
  const { user } = useAuth();
  const userId = user?.id ?? null;
  const pathname = usePathname();
  const [unreadCount, setUnreadCount] = useState(0);
  const [reminders, setReminders] = useState<Notification[]>([]);
  const lastRequest = useRef(0);

  // Luôn hỏi lại server thay vì tự cộng trừ, để không lệch khi mở nhiều tab. Lỗi thì giữ số cũ
  const refreshUnread = useCallback(async () => {
    const request = ++lastRequest.current;
    const count = await getUnreadCount().catch(() => null);
    if (count !== null && request === lastRequest.current) setUnreadCount(count);
  }, []);

  useEffect(() => {
    if (userId === null) return;
    const unsubscribe = subscribeNotifications(({ data }) => {
      void refreshUnread();
      if (data.type === "STREAK_AT_RISK") {
        setReminders((prev) => [data, ...prev.filter((r) => r.id !== data.id)].slice(0, MAX_POPUPS));
      }
    });
    const stopResync = onResync(() => void refreshUnread());
    // Quay lại tab: có thể đã đọc ở tab hoặc thiết bị khác
    const onVisible = () => {
      if (document.visibilityState === "visible") void refreshUnread();
    };
    document.addEventListener("visibilitychange", onVisible);
    connectRealtime();
    void refreshUnread();
    return () => {
      unsubscribe();
      stopResync();
      document.removeEventListener("visibilitychange", onVisible);
      disconnectRealtime();
      setUnreadCount(0);
      setReminders([]);
    };
  }, [userId, refreshUnread]);

  const markRead = useCallback(
    async (notificationId: number) => {
      await markNotificationRead(notificationId);
      setReminders((prev) => prev.filter((r) => r.id !== notificationId));
      await refreshUnread();
    },
    [refreshUnread],
  );

  const markAllRead = useCallback(async () => {
    await markAllNotificationsRead();
    setReminders([]);
    await refreshUnread();
  }, [refreshUnread]);

  const value = useMemo(() => ({ unreadCount, markRead, markAllRead }), [unreadCount, markRead, markAllRead]);

  return (
    <NotificationContext.Provider value={value}>
      {children}
      {/* Trung tâm thông báo đã hiện sẵn cảnh báo trong danh sách */}
      {pathname !== "/notifications" && (
        <StreakReminderPopup
          reminders={reminders}
          onDismiss={(id) => setReminders((prev) => prev.filter((r) => r.id !== id))}
          onOpen={(id) => {
            setReminders((prev) => prev.filter((r) => r.id !== id));
            // Đánh dấu lỗi thì thông báo vẫn còn trong trung tâm thông báo
            markRead(id).catch(() => undefined);
          }}
        />
      )}
    </NotificationContext.Provider>
  );
}

export function useNotifications(): NotificationContextValue {
  const ctx = useContext(NotificationContext);
  if (!ctx) throw new Error("useNotifications phải dùng bên trong <NotificationProvider>");
  return ctx;
}
