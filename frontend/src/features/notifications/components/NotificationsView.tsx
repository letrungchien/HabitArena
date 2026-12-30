"use client";

import Link from "next/link";
import { useCallback, useEffect, useRef, useState } from "react";
import { NavIcon } from "@/components/icons/NavIcon";
import { Toast, useToast } from "@/components/ui/Toast";
import { LoadError, PRIMARY_BUTTON, SECONDARY_BUTTON } from "@/features/challenges/components/ui";
import { checkInUrl, dayLabel, localDay, timeLabel } from "@/features/notifications/format";
import { useNotifications } from "@/features/notifications/NotificationProvider";
import { detectBrowserTimezone } from "@/features/profile/timezones";
import { TodayIcon } from "@/features/today/components/TodayIcons";
import { useNow } from "@/features/today/time";
import { toApiError } from "@/lib/api";
import { onResync, subscribeNotifications } from "@/lib/realtime";
import { getNotifications, NOTIFICATION_PAGE_SIZE, type NotificationQuery } from "@/services/notification.service";
import { getMyProfile } from "@/services/profile.service";
import type { Notification, NotificationType } from "@/types/notification";

type Filter = "all" | "unread" | "streak" | "challenge";

const FILTERS: { id: Filter; label: string; query: NotificationQuery; empty: string }[] = [
  { id: "all", label: "Tất cả", query: {}, empty: "Bạn chưa có thông báo nào" },
  { id: "unread", label: "Chưa đọc", query: { unreadOnly: true }, empty: "Bạn đã đọc hết thông báo" },
  { id: "streak", label: "Giữ chuỗi", query: { type: "STREAK_AT_RISK" }, empty: "Chưa có cảnh báo mất chuỗi nào" },
  {
    id: "challenge",
    label: "Thử thách",
    query: { type: "CHALLENGE_CHECKIN" },
    empty: "Chưa có hoạt động nào trong thử thách của bạn",
  },
];

function matches(item: Notification, { unreadOnly, type }: NotificationQuery): boolean {
  return (!unreadOnly || !item.read) && (!type || item.type === type);
}

/** Trung tâm thông báo (T062, US-09.3): lọc, tải thêm, đánh dấu đã đọc và tự thêm thông báo mới. */
export function NotificationsView() {
  const { unreadCount, markRead, markAllRead } = useNotifications();
  const { toast, show, dismiss } = useToast();
  const now = useNow();
  const [timezone, setTimezone] = useState<string | null>(null);
  const [filter, setFilter] = useState<Filter>("all");
  const [items, setItems] = useState<Notification[]>([]);
  const [status, setStatus] = useState<"loading" | "ready" | "error">("loading");
  const [errorMessage, setErrorMessage] = useState("");
  const [hasMore, setHasMore] = useState(false);
  const [busy, setBusy] = useState(false);
  const lastLoad = useRef(0);
  const { query, empty } = FILTERS.find((f) => f.id === filter)!;

  useEffect(() => {
    getMyProfile().then(
      (p) => setTimezone(p.timezoneIana),
      () => setTimezone(detectBrowserTimezone()),
    );
  }, []);

  const load = useCallback(async () => {
    const request = ++lastLoad.current;
    try {
      const page = await getNotifications(query, 0);
      if (request !== lastLoad.current) return;
      // Giữ lại thông báo tới qua WebSocket trong lúc chờ response
      const newestId = page.items[0]?.id ?? 0;
      setItems((prev) => [...prev.filter((n) => n.id > newestId), ...page.items]);
      setHasMore(page.hasMore);
      setStatus("ready");
    } catch (err) {
      if (request !== lastLoad.current) return;
      setErrorMessage(toApiError(err).message);
      // Đã có danh sách thì giữ lại, chỉ lần tải đầu mới thay bằng khung lỗi
      setStatus((prev) => (prev === "ready" ? prev : "error"));
    }
  }, [query]);

  useEffect(() => {
    setItems([]);
    setStatus("loading");
    const unsubscribe = subscribeNotifications(({ data }) => {
      if (matches(data, query)) setItems((prev) => (prev.some((n) => n.id === data.id) ? prev : [data, ...prev]));
    });
    const stopResync = onResync(() => void load());
    void load();
    return () => {
      unsubscribe();
      stopResync();
    };
  }, [query, load]);

  async function loadMore() {
    const request = lastLoad.current;
    setBusy(true);
    try {
      // Danh sách trên server đã dịch chuyển khi có thông báo mới hoặc vừa đọc bớt, nên tính trang theo
      // số dòng còn khớp bộ lọc rồi bỏ các dòng trùng
      const offset = items.filter((n) => matches(n, query)).length;
      const page = await getNotifications(query, Math.floor(offset / NOTIFICATION_PAGE_SIZE));
      if (request !== lastLoad.current) return;
      setItems((prev) => [...prev, ...page.items.filter((n) => !prev.some((p) => p.id === n.id))]);
      setHasMore(page.hasMore);
    } catch (err) {
      show("error", toApiError(err).message);
    } finally {
      setBusy(false);
    }
  }

  async function handleRead(id: number) {
    try {
      await markRead(id);
      setItems((prev) => prev.map((n) => (n.id === id ? { ...n, read: true } : n)));
    } catch (err) {
      show("error", toApiError(err).message);
    }
  }

  async function handleReadAll() {
    setBusy(true);
    try {
      await markAllRead();
      setItems((prev) => prev.map((n) => ({ ...n, read: true })));
      if (query.unreadOnly) setHasMore(false);
      show("success", "Đã đánh dấu tất cả là đã đọc.");
    } catch (err) {
      show("error", toApiError(err).message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="mx-auto max-w-4xl space-y-5">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <h2 className="text-2xl font-extrabold tracking-tight text-slate-900 sm:text-3xl">Trung tâm thông báo</h2>
          <p className="mt-1 text-slate-600">Nhắc giữ chuỗi và hoạt động trong các thử thách của bạn.</p>
        </div>
        <button
          type="button"
          onClick={handleReadAll}
          disabled={busy || unreadCount === 0}
          className={SECONDARY_BUTTON}
        >
          Đánh dấu tất cả đã đọc
        </button>
      </div>

      <div role="group" aria-label="Lọc thông báo" className="flex flex-wrap gap-2">
        {FILTERS.map(({ id, label }) => (
          <button
            key={id}
            type="button"
            aria-pressed={filter === id}
            onClick={() => setFilter(id)}
            className={`rounded-[12px] px-4 py-2.5 text-sm font-semibold whitespace-nowrap transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary-600 ${
              filter === id ? "bg-primary-600 text-white" : "bg-white text-slate-700 hover:bg-slate-100"
            }`}
          >
            {label}
            {id === "unread" && ` (${unreadCount})`}
          </button>
        ))}
      </div>

      {status === "error" ? (
        <LoadError title="Không tải được thông báo" message={errorMessage}>
          <button
            type="button"
            onClick={() => {
              setStatus("loading");
              void load();
            }}
            className={PRIMARY_BUTTON}
          >
            Thử lại
          </button>
        </LoadError>
      ) : status === "loading" || timezone === null ? (
        <div className="space-y-3" aria-busy="true" aria-label="Đang tải thông báo">
          {[0, 1, 2].map((i) => (
            <div key={i} className="h-24 animate-pulse rounded-[16px] bg-white" />
          ))}
        </div>
      ) : items.length === 0 ? (
        <div className="rounded-[16px] border border-dashed border-slate-300 bg-white p-8 text-center sm:p-12">
          <p className="text-lg font-semibold text-slate-900">{empty}</p>
          <p className="mt-1 text-slate-600">Thông báo mới sẽ tự hiện ở đây.</p>
        </div>
      ) : (
        <NotificationGroups items={items} now={now} timezone={timezone} onRead={handleRead} />
      )}

      {status === "ready" && hasMore && (
        <div className="text-center">
          <button type="button" onClick={loadMore} disabled={busy} className={SECONDARY_BUTTON}>
            {busy ? "Đang tải..." : "Xem thêm"}
          </button>
        </div>
      )}

      <Toast toast={toast} onDismiss={dismiss} />
    </div>
  );
}

/** Nhóm theo ngày địa phương của người dùng. */
function NotificationGroups({
  items,
  now,
  timezone,
  onRead,
}: {
  items: Notification[];
  now: Date;
  timezone: string;
  onRead: (id: number) => void;
}) {
  const today = localDay(now, timezone);
  const groups = new Map<string, Notification[]>();
  for (const item of items) {
    const day = localDay(new Date(item.createdAt), timezone);
    groups.set(day, [...(groups.get(day) ?? []), item]);
  }
  return [...groups].map(([day, group]) => (
    <section key={day} aria-labelledby={`day-${day}`}>
      <h3 id={`day-${day}`} className="mb-3 text-sm font-semibold text-slate-600">
        {dayLabel(day, today)}
      </h3>
      <ul className="space-y-3">
        {group.map((item) => (
          <li key={item.id}>
            <NotificationRow
              item={item}
              time={timeLabel(item.createdAt, now, timezone)}
              canCheckIn={item.type === "STREAK_AT_RISK" && item.localDate === today}
              onRead={onRead}
            />
          </li>
        ))}
      </ul>
    </section>
  ));
}

function NotificationRow({
  item,
  time,
  canCheckIn,
  onRead,
}: {
  item: Notification;
  time: string;
  /** Chỉ khi vẫn còn trong ngày được nhắc, qua ngày thì không check-in bù được */
  canCheckIn: boolean;
  onRead: (id: number) => void;
}) {
  return (
    <article
      className={`flex items-start gap-4 rounded-[16px] border p-4 shadow-sm sm:p-5 ${
        item.read ? "border-slate-200/80 bg-white/70" : "border-primary-200 bg-white"
      }`}
    >
      <TypeIcon type={item.type} />
      <div className="min-w-0 flex-1">
        <div className="flex items-start justify-between gap-3">
          <p className={`min-w-0 break-words text-slate-900 ${item.read ? "font-medium" : "font-semibold"}`}>
            {item.title}
            {!item.read && <span className="sr-only"> (chưa đọc)</span>}
          </p>
          <span className="flex shrink-0 items-center gap-2 pt-0.5 text-sm text-slate-600">
            {time}
            {!item.read && <span aria-hidden="true" className="size-2.5 rounded-full bg-primary-600" />}
          </span>
        </div>
        <p className="mt-1 text-sm break-words text-slate-600">{item.message}</p>
        {(canCheckIn || !item.read) && (
          <div className="mt-3 flex flex-wrap items-center gap-x-4 gap-y-2">
            {canCheckIn && (
              <Link
                href={checkInUrl(item)}
                onClick={() => {
                  if (!item.read) onRead(item.id);
                }}
                className="inline-flex rounded-[10px] bg-primary-600 px-4 py-2 text-sm font-semibold text-white hover:bg-primary-700 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary-600"
              >
                Check-in ngay
              </Link>
            )}
            {!item.read && (
              <button
                type="button"
                onClick={() => onRead(item.id)}
                aria-label={`Đánh dấu đã đọc: ${item.title}`}
                className="py-1 text-sm font-semibold text-primary-700 hover:underline"
              >
                Đánh dấu đã đọc
              </button>
            )}
          </div>
        )}
      </div>
    </article>
  );
}

function TypeIcon({ type }: { type: NotificationType }) {
  const tile = "inline-flex size-11 shrink-0 items-center justify-center rounded-[12px]";
  switch (type) {
    case "STREAK_AT_RISK":
      return (
        <span className={`${tile} bg-red-100 text-red-700`}>
          <TodayIcon name="alert" className="size-6" />
        </span>
      );
    case "CHALLENGE_CHECKIN":
      return (
        <span className={`${tile} bg-emerald-100 text-emerald-700`}>
          <NavIcon name="habits" />
        </span>
      );
    case "LEADERBOARD_RANK_UP":
      return (
        <span className={`${tile} bg-orange-100 text-orange-700`}>
          <NavIcon name="leaderboard" />
        </span>
      );
    case "SYSTEM":
      return (
        <span className={`${tile} bg-primary-50 text-primary-700`}>
          <NavIcon name="notifications" />
        </span>
      );
  }
}
