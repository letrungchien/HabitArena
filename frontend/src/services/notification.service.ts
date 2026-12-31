import { api, toApiError } from "@/lib/api";
import type { SuccessEnvelope } from "@/types/api";
import type { Notification, NotificationType } from "@/types/notification";

export const NOTIFICATION_PAGE_SIZE = 20;

export interface NotificationQuery {
  unreadOnly?: boolean;
  type?: NotificationType;
}

export interface NotificationPage {
  items: Notification[];
  hasMore: boolean;
}

/** GET /notifications — thông báo của tôi, mới nhất trước. */
export async function getNotifications(query: NotificationQuery, page: number): Promise<NotificationPage> {
  try {
    const res = await api.get<SuccessEnvelope<Notification[]>>("/notifications", {
      params: { ...query, page, size: NOTIFICATION_PAGE_SIZE },
    });
    return { items: res.data.data, hasMore: page + 1 < Number(res.data.meta?.totalPages ?? 0) };
  } catch (err) {
    throw toApiError(err);
  }
}

/** GET /notifications/unread-count — số trên chuông. */
export async function getUnreadCount(): Promise<number> {
  try {
    const res = await api.get<SuccessEnvelope<{ unreadCount: number }>>("/notifications/unread-count");
    return res.data.data.unreadCount;
  } catch (err) {
    throw toApiError(err);
  }
}

/** PATCH /notifications/{id}/read — gọi lại lần nữa không báo lỗi. */
export async function markNotificationRead(notificationId: number): Promise<void> {
  try {
    await api.patch(`/notifications/${notificationId}/read`);
  } catch (err) {
    throw toApiError(err);
  }
}

/** PATCH /notifications/read-all. */
export async function markAllNotificationsRead(): Promise<void> {
  try {
    await api.patch("/notifications/read-all");
  } catch (err) {
    throw toApiError(err);
  }
}
