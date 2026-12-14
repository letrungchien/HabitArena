# HabitArena – WebSocket (STOMP) và Kafka Event Contract

> Phần bổ sung của API contract (T006) cho kênh realtime và sự kiện bất đồng bộ.
> Endpoint REST xem [`openapi.yaml`](./openapi.yaml) và [`README.md`](./README.md).

---

## 1. WebSocket STOMP

### 1.1. Kết nối

| Hạng mục | Giá trị |
| --- | --- |
| URL | `ws://localhost:8080/ws` (qua Gateway, định tuyến tới challenge-service `:8083`) |
| Giao thức | STOMP 1.2 trên WebSocket thuần (client: `@stomp/stompjs`) |
| Xác thực | Header `Authorization: Bearer <accessToken>` trong frame `CONNECT`. Token thiếu/sai/hết hạn → server gửi frame `ERROR` và đóng kết nối |
| Heartbeat | `10000,10000` (10 giây mỗi chiều) |
| Tiền tố | Broker: `/topic` (nhóm), `/queue` (cá nhân); điểm đến của người dùng: `/user` |

```ts
// Ví dụ phía frontend
const client = new Client({
  brokerURL: process.env.NEXT_PUBLIC_WS_URL,            // ws://localhost:8080/ws
  connectHeaders: { Authorization: `Bearer ${accessToken}` },
  heartbeatIncoming: 10000,
  heartbeatOutgoing: 10000,
  reconnectDelay: 0, // tự quản lý backoff, xem mục 1.4
});
```

### 1.2. Kênh subscribe

| Destination | Ai được subscribe | Sự kiện đẩy |
| --- | --- | --- |
| `/topic/challenges/{challengeId}/leaderboard` | Host hoặc participant `ACTIVE` của thử thách | `LEADERBOARD_UPDATED` |
| `/topic/challenges/{challengeId}/activity` | Host hoặc participant `ACTIVE` của thử thách | `MEMBER_CHECKED_IN` |
| `/user/queue/notifications` | Chính người dùng (theo `sub` trong JWT) | `NOTIFICATION_CREATED` (gồm `STREAK_AT_RISK`, `CHALLENGE_CHECKIN`, `LEADERBOARD_RANK_UP`) |

Kiểm tra quyền thực hiện trong `ChannelInterceptor` ở frame `SUBSCRIBE`. Không có quyền → frame `ERROR` với `message: NOT_CHALLENGE_MEMBER`, subscription bị từ chối. Client **không** gửi message lên server (kênh chỉ đọc).

### 1.3. Payload

Mọi message có chung khung:

```json
{
  "type": "LEADERBOARD_UPDATED",
  "version": 1,
  "occurredAtUtc": "2026-12-30T14:10:06Z",
  "data": { }
}
```

**`LEADERBOARD_UPDATED`** – gửi tới `/topic/challenges/{id}/leaderboard` sau khi `ZINCRBY` thành công:

```json
{
  "type": "LEADERBOARD_UPDATED",
  "version": 1,
  "occurredAtUtc": "2026-12-30T14:10:06Z",
  "data": {
    "challengeId": 7,
    "changedUserId": 101,
    "deltaXp": 25,
    "top": [
      { "rank": 1, "userId": 102, "displayName": "Minh Anh", "totalXp": 340, "currentStreak": 12 },
      { "rank": 2, "userId": 101, "displayName": "Lê Trung Chiến", "totalXp": 315, "currentStreak": 6 },
      { "rank": 3, "userId": 103, "displayName": "Hoàng Nam", "totalXp": 290, "currentStreak": 4 }
    ]
  }
}
```

`top` chứa tối đa 20 dòng đầu. Client tự tính "↑ hạng" bằng cách so với bản trước; nếu người dùng nằm ngoài top, gọi lại `GET /challenges/{id}/leaderboard` để lấy `me`.

**`MEMBER_CHECKED_IN`** – gửi tới `/topic/challenges/{id}/activity`:

```json
{
  "type": "MEMBER_CHECKED_IN",
  "version": 1,
  "occurredAtUtc": "2026-12-30T14:10:06Z",
  "data": {
    "challengeId": 7,
    "userId": 101,
    "displayName": "Lê Trung Chiến",
    "habitTitle": "Đọc sách",
    "localDate": "2026-12-30",
    "xpGained": 25,
    "currentStreak": 6
  }
}
```

**`NOTIFICATION_CREATED`** – gửi tới `/user/queue/notifications`; `data` có cùng cấu trúc với schema `Notification` trong OpenAPI:

```json
{
  "type": "NOTIFICATION_CREATED",
  "version": 1,
  "occurredAtUtc": "2026-12-30T14:00:02Z",
  "data": {
    "id": 3001,
    "type": "STREAK_AT_RISK",
    "refId": 12,
    "localDate": "2026-12-30",
    "title": "Sắp mất chuỗi 6 ngày!",
    "message": "Còn 3 giờ để check-in \"Đọc sách\".",
    "read": false,
    "createdAt": "2026-12-30T14:00:02Z"
  }
}
```

### 1.4. Reconnect và đồng bộ lại

1. Mất kết nối → badge chuyển "Đang kết nối lại…", thử lại sau 2s → 4s → 8s → 16s → 30s (giữ 30s cho các lần sau).
2. Nếu frame `ERROR` báo token hết hạn → gọi `POST /auth/refresh` trước khi kết nối lại.
3. Kết nối lại thành công → subscribe lại các kênh, rồi gọi REST để bù dữ liệu bị lỡ:
   `GET /challenges/{id}/leaderboard` và `GET /notifications/unread-count` (+ `GET /notifications?unreadOnly=true` nếu đang mở trung tâm thông báo).
4. Realtime chỉ là kênh tăng tốc; REST luôn là nguồn đúng.

---

## 2. Kafka Event

### 2.1. Quy ước

| Hạng mục | Giá trị |
| --- | --- |
| Định dạng | JSON UTF-8, có `eventId` (UUID v4 hoặc khóa xác định), `eventType`, `payloadVersion`, `occurredAtUtc`, `payload` |
| Partition key | `userId` (giữ thứ tự sự kiện của cùng một người dùng) |
| Producer | Outbox Relay trong habit-service đọc `outbox_events` trạng thái `NEW` (mỗi 1 giây, lô 100), publish với `acks=all`, idempotent producer, rồi đánh dấu `PUBLISHED`; lỗi tăng `retry_count`, quá 10 lần chuyển `FAILED` |
| Consumer | challenge-service; mỗi message xử lý trong một transaction: `INSERT processed_events` trước (trùng PK → bỏ qua), sau đó ghi `xp_ledger` / `notifications`; commit offset sau khi commit DB |
| Tiến hóa schema | Thêm trường mới là tương thích ngược; đổi/xóa trường thì tạo topic `.v2` |

| Topic | Event | Consumer group |
| --- | --- | --- |
| `habit.checkin.completed.v1` | `CheckInCompleted` | `challenge-xp` |
| `habit.streak.at_risk.v1` | `StreakAtRiskReminder` | `challenge-notification` |

### 2.2. `CheckInCompleted` (v1)

```json
{
  "eventId": "7c1e2a90-4b3f-4e11-9c2a-1a2b3c4d5e6f",
  "eventType": "CheckInCompleted",
  "payloadVersion": "v1",
  "occurredAtUtc": "2026-12-30T14:10:05Z",
  "payload": {
    "checkInId": 901,
    "habitId": 12,
    "habitTitle": "Đọc sách",
    "userId": 101,
    "displayName": "Lê Trung Chiến",
    "localDate": "2026-12-30",
    "achievedValue": 30,
    "completed": true,
    "currentStreak": 6,
    "baseXp": 20,
    "streakBonusXp": 5
  }
}
```

**Quy tắc XP (tính ở habit-service khi tạo event):**

- `baseXp = 20` nếu `completed = true`, `10` nếu chưa đạt mục tiêu.
- `streakBonusXp = min(currentStreak, 10)` → tối đa +10 mỗi ngày.

**Xử lý ở challenge-service:**

1. `INSERT processed_events(eventId, 'challenge-xp')`; trùng → bỏ qua message.
2. Tìm participant `ACTIVE` có `user_id = userId` và `linked_habit_id = habitId` thuộc thử thách `ACTIVE` mà `localDate` nằm trong `[start_date, end_date]`.
3. Với mỗi thử thách: `INSERT xp_ledger(eventId, userId, challengeId, baseXp + streakBonusXp, 'DAILY_CHECK_IN')` (UNIQUE `(event_id, challenge_id)`), và `INSERT notifications` loại `CHALLENGE_CHECKIN` (`ref_id = checkInId`) cho các thành viên khác.
4. Sau khi commit: `ZINCRBY leaderboard:challenge:{id} delta userId`, đẩy `MEMBER_CHECKED_IN`, `LEADERBOARD_UPDATED` và `NOTIFICATION_CREATED`.

### 2.3. `StreakAtRiskReminder` (v1)

```json
{
  "eventId": "rem-101-12-2026-12-30",
  "eventType": "StreakAtRiskReminder",
  "payloadVersion": "v1",
  "occurredAtUtc": "2026-12-30T14:00:00Z",
  "payload": {
    "userId": 101,
    "habitId": 12,
    "habitTitle": "Đọc sách 30 phút",
    "localDate": "2026-12-30",
    "timezoneIana": "Asia/Ho_Chi_Minh",
    "currentStreak": 6,
    "hoursRemaining": 3
  }
}
```

- `eventId` xác định `rem-{userId}-{habitId}-{localDate}` → scheduler chạy lặp tạo cùng `eventId`; `UNIQUE(event_id)` ở `outbox_events` chặn ghi trùng ngay từ nguồn.
- Consumer ghi `notifications(user_id, ref_id = habitId, local_date, 'STREAK_AT_RISK')`; trùng UNIQUE → bỏ qua, không đẩy WebSocket lần hai.
