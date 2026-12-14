# HabitArena – Thiết kế ERD và ranh giới dữ liệu (T005)

> **Task:** T005 – Thiết kế ERD tổng thể và ranh giới dữ liệu từng service
> **Phiên bản:** v1.0 · **Ngày:** 15/12/2026 · **Người thực hiện:** Lê Trung Chiến
> **Hệ quản trị:** MySQL 8.0, InnoDB, `utf8mb4_unicode_ci`, múi giờ kết nối `+00:00` (mọi `TIMESTAMP` lưu UTC)
> **Nguồn đối chiếu:** Tài liệu Đặc tả mục 5, Hồ sơ Tổng hợp chương 5 và Phụ lục A (`init-databases.sql`)
> **File đi kèm:** [`habitarena.dbml`](./habitarena.dbml) – dán vào <https://dbdiagram.io> để xuất ảnh PNG/PDF chèn vào báo cáo.
> **Ảnh sẵn để chèn Word:** [`images/`](./images) – `erd-tong-quan.png`, `erd-auth-db.png`, `erd-habit-db.png`, `erd-challenge-db.png` (render từ các sơ đồ Mermaid bên dưới).

---

## 1. Ranh giới dữ liệu (Database-per-Service)

| Database | Service sở hữu | Số bảng | Bảng |
| --- | --- | --- | --- |
| `auth_db` | auth-service (`:8081`) | 4 | `roles`, `users`, `refresh_tokens`, `user_profiles` |
| `habit_db` | habit-service (`:8082`) | 7 | `categories`, `habits`, `habit_schedules`, `habit_sessions`, `habit_check_ins`, `outbox_events`, `ai_recommendations` |
| `challenge_db` | challenge-service (`:8083`) | 5 | `challenges`, `challenge_participants`, `xp_ledger`, `processed_events`, `notifications` |

**Nguyên tắc:**

1. Mỗi service chỉ đọc/ghi database của mình bằng tài khoản MySQL riêng (`habitarena_auth`, `habitarena_habit`, `habitarena_challenge`).
2. **Không có khóa ngoại xuyên database.** Các cột như `habits.user_id` hay `challenges.host_user_id` là *tham chiếu logic* tới `auth_db.users.id`; tính hợp lệ được đảm bảo bởi JWT (userId lấy từ token) hoặc API nội bộ giữa các service.
3. Dữ liệu đi từ habit-service sang challenge-service qua Kafka (Transactional Outbox), không truy vấn chéo DB.
4. Ràng buộc chống trùng (check-in, phiên, XP, thông báo) được gia cố ở tầng DB bằng `UNIQUE`, không chỉ dựa vào code.

---

## 2. Sơ đồ tổng quan (16 bảng, 3 database)

Đường liền `--` là khóa ngoại thật trong cùng database. Đường chấm `..` là tham chiếu logic xuyên database (không có FK).

```mermaid
erDiagram
    %% ===== auth_db =====
    roles ||--o{ users : "phân quyền"
    users ||--o{ refresh_tokens : "sở hữu"
    users ||--|| user_profiles : "có hồ sơ"

    %% ===== habit_db =====
    categories ||--o{ habits : "phân loại"
    habits ||--|| habit_schedules : "lịch lặp"
    habits ||--o{ habit_sessions : "phiên bấm giờ"
    habits ||--o{ habit_check_ins : "check-in"
    habit_sessions |o--o{ habit_check_ins : "tạo từ phiên"
    habits ||--o{ ai_recommendations : "đề xuất AI"
    habit_check_ins ||..o{ outbox_events : "sinh sự kiện"

    %% ===== challenge_db =====
    challenges ||--o{ challenge_participants : "thành viên"
    challenges ||--o{ xp_ledger : "sổ cái XP"

    %% ===== Tham chiếu logic xuyên database =====
    users ||..o{ habits : "user_id"
    users ||..o{ challenges : "host_user_id"
    users ||..o{ challenge_participants : "user_id"
    habits |o..o{ challenge_participants : "linked_habit_id"
    users ||..o{ xp_ledger : "user_id"
    users ||..o{ notifications : "user_id"
    outbox_events ||..o| processed_events : "event_id (qua Kafka)"
    outbox_events ||..o{ xp_ledger : "event_id (qua Kafka)"
```

---

## 3. `auth_db` – Auth Service

```mermaid
erDiagram
    roles ||--o{ users : "role_id"
    users ||--o{ refresh_tokens : "user_id"
    users ||--|| user_profiles : "user_id"

    roles {
        bigint id PK
        varchar(50) name UK "MEMBER | CHALLENGE_HOST | SYSTEM_ADMIN"
        varchar(255) description
    }
    users {
        bigint id PK
        bigint role_id FK
        varchar(150) email UK
        varchar(255) password_hash "BCrypt"
        tinyint is_active "mặc định 1"
        timestamp created_at
    }
    refresh_tokens {
        bigint id PK
        bigint user_id FK
        varchar(255) token_hash UK "SHA-256 của refresh token"
        timestamp expires_at
        tinyint revoked "mặc định 0"
        timestamp created_at
    }
    user_profiles {
        bigint id PK
        bigint user_id FK,UK "1-1 với users"
        varchar(100) display_name
        varchar(500) avatar_url
        varchar(64) timezone_iana "mặc định Asia/Ho_Chi_Minh"
        tinyint reminder_enabled "mặc định 1"
        tinyint reminder_hour "0..23, mặc định 21"
        varchar(20) privacy_level "PUBLIC | FRIENDS | PRIVATE"
        timestamp updated_at
    }
```

| Bảng | Khóa & ràng buộc | Chỉ mục | Ghi chú |
| --- | --- | --- | --- |
| `roles` | PK `id`; `UNIQUE(name)`; `CHECK name IN (MEMBER, CHALLENGE_HOST, SYSTEM_ADMIN)` | – | Seed 3 vai trò khi khởi tạo. |
| `users` | PK `id`; `UNIQUE(email)`; FK `role_id → roles.id` (RESTRICT) | `(role_id, is_active)` | Email lưu dạng chữ thường. Không lưu mật khẩu rõ. |
| `refresh_tokens` | PK `id`; `UNIQUE(token_hash)`; FK `user_id → users.id` (CASCADE) | `(user_id, revoked, expires_at)` | Rotation: mỗi lần refresh thu hồi token cũ, tạo token mới. |
| `user_profiles` | PK `id`; `UNIQUE(user_id)`; FK `user_id → users.id` (CASCADE); `CHECK reminder_hour BETWEEN 0 AND 23`; `CHECK privacy_level IN (...)` | `(reminder_enabled, timezone_iana, reminder_hour)` | Chỉ mục phục vụ scheduler tìm người dùng cần nhắc. |

---

## 4. `habit_db` – Habit Service

```mermaid
erDiagram
    categories ||--o{ habits : "category_id"
    habits ||--|| habit_schedules : "habit_id"
    habits ||--o{ habit_sessions : "habit_id"
    habits ||--o{ habit_check_ins : "habit_id"
    habit_sessions |o--o{ habit_check_ins : "session_id"
    habits ||--o{ ai_recommendations : "habit_id"

    categories {
        bigint id PK
        varchar(100) name UK
        varchar(100) slug UK
        varchar(50) icon
        tinyint is_active
    }
    habits {
        bigint id PK
        bigint user_id "logic -> auth_db.users.id"
        bigint category_id FK
        varchar(150) title
        varchar(30) unit "phút, trang, km..."
        int target_value "> 0"
        varchar(20) status "ACTIVE | PAUSED | ARCHIVED"
        int current_streak
        int best_streak
        timestamp created_at
        timestamp updated_at
    }
    habit_schedules {
        bigint id PK
        bigint habit_id FK,UK "1-1 với habits"
        varchar(20) frequency_type "DAILY | WEEKLY | CUSTOM"
        tinyint days_of_week_mask "1..127, T2=1 ... CN=64"
        date start_date
        date end_date "NULL = không giới hạn"
    }
    habit_sessions {
        bigint id PK
        bigint habit_id FK
        bigint user_id "logic -> auth_db.users.id"
        varchar(20) status "RUNNING | PAUSED | COMPLETED | EXPIRED | CANCELLED"
        timestamp started_at
        timestamp last_resumed_at
        timestamp ended_at
        int accumulated_sec ">= 0"
        timestamp expires_at
        bigint active_lock_key UK "cột sinh: habit_id khi RUNNING/PAUSED"
    }
    habit_check_ins {
        bigint id PK
        bigint habit_id FK
        bigint user_id "logic -> auth_db.users.id"
        bigint session_id FK "NULL nếu check-in 1 chạm"
        date local_date "ngày địa phương theo timezone_iana"
        int achieved_value "> 0"
        tinyint is_completed
        timestamp checked_in_at_utc
        varchar(500) note
    }
    outbox_events {
        bigint id PK
        varchar(64) event_id UK "UUID v4 hoặc rem-{user}-{habit}-{date}"
        varchar(50) aggregate_type "HABIT_CHECK_IN | STREAK_REMINDER"
        bigint aggregate_id
        varchar(80) event_type "CheckInCompleted | StreakAtRiskReminder"
        varchar(16) payload_version "v1"
        json payload_json
        varchar(20) status "NEW | PUBLISHED | FAILED"
        int retry_count
        timestamp created_at
        timestamp published_at
    }
    ai_recommendations {
        bigint id PK
        bigint user_id "logic -> auth_db.users.id"
        bigint habit_id FK
        text summary_text
        int suggested_target "> 0"
        tinyint suggested_days "số ngày/tuần 1..7"
        varchar(500) rationale
        varchar(30) status "PENDING_CONFIRMATION | ACCEPTED | REJECTED"
        timestamp created_at
        timestamp confirmed_at
    }
```

| Bảng | Khóa & ràng buộc | Chỉ mục | Ghi chú |
| --- | --- | --- | --- |
| `categories` | PK `id`; `UNIQUE(name)`; `UNIQUE(slug)` | `(is_active)` | Seed 5 danh mục; cache Redis có TTL. |
| `habits` | PK `id`; FK `category_id → categories.id` (RESTRICT); `CHECK target_value > 0`; `CHECK status IN (...)` | `(user_id, status)`, `(user_id, status, current_streak)` | `current_streak`/`best_streak` là giá trị dẫn xuất, cập nhật trong transaction check-in. |
| `habit_schedules` | PK `id`; `UNIQUE(habit_id)`; FK `habit_id → habits.id` (CASCADE); `CHECK days_of_week_mask BETWEEN 1 AND 127`; `CHECK end_date IS NULL OR end_date >= start_date` | – | Bitmask: T2=1, T3=2, T4=4, T5=8, T6=16, T7=32, CN=64 (127 = mỗi ngày). |
| `habit_sessions` | PK `id`; FK `habit_id → habits.id` (CASCADE); `UNIQUE(active_lock_key)`; `CHECK status IN (...)` | `(user_id, status)`, `(status, expires_at)` | `active_lock_key` là cột sinh (`STORED`) bằng `habit_id` khi phiên `RUNNING`/`PAUSED`, `NULL` khi kết thúc → tối đa 1 phiên mở mỗi habit kể cả khi request đồng thời. |
| `habit_check_ins` | PK `id`; `UNIQUE(habit_id, local_date)`; FK `habit_id → habits.id` (CASCADE); FK `session_id → habit_sessions.id` (SET NULL); `CHECK achieved_value > 0` | `(user_id, local_date)`, `(habit_id, local_date DESC)` | Chống check-in trùng/đồng thời ở tầng DB. |
| `outbox_events` | PK `id`; `UNIQUE(event_id)`; `CHECK status IN (NEW, PUBLISHED, FAILED)` | `(status, created_at)` | Ghi cùng transaction với check-in hoặc job nhắc chuỗi. |
| `ai_recommendations` | PK `id`; FK `habit_id → habits.id` (CASCADE); `CHECK suggested_target > 0`; `CHECK suggested_days BETWEEN 1 AND 7`; `CHECK status IN (...)` | `(user_id, status, created_at DESC)` | Chỉ cập nhật `habits.target_value` khi `ACCEPTED`. |

---

## 5. `challenge_db` – Challenge Service

```mermaid
erDiagram
    challenges ||--o{ challenge_participants : "challenge_id"
    challenges ||--o{ xp_ledger : "challenge_id"

    challenges {
        bigint id PK
        bigint host_user_id "logic -> auth_db.users.id"
        varchar(150) title
        text description
        varchar(32) invite_code UK
        varchar(255) target_rule
        date start_date
        date end_date ">= start_date"
        varchar(20) status "UPCOMING | ACTIVE | COMPLETED | CANCELLED"
        timestamp created_at
        timestamp updated_at
    }
    challenge_participants {
        bigint id PK
        bigint challenge_id FK "UK cùng user_id"
        bigint user_id "logic -> auth_db.users.id"
        bigint linked_habit_id "logic -> habit_db.habits.id"
        varchar(20) role_in_challenge "HOST | MEMBER"
        varchar(20) status "ACTIVE | LEFT"
        timestamp joined_at
        timestamp left_at
    }
    xp_ledger {
        bigint id PK
        varchar(64) event_id "UK cùng challenge_id"
        bigint user_id "logic -> auth_db.users.id"
        bigint challenge_id FK
        int delta_xp "<> 0"
        varchar(100) reason "DAILY_CHECK_IN | MANUAL_ADJUSTMENT"
        timestamp created_at
    }
    processed_events {
        varchar(64) event_id PK
        varchar(80) consumer_group PK
        timestamp processed_at
    }
    notifications {
        bigint id PK
        bigint user_id "logic -> auth_db.users.id"
        bigint ref_id "habit_id | challenge_id | check_in_id"
        date local_date
        varchar(40) notif_type "STREAK_AT_RISK | CHALLENGE_CHECKIN | LEADERBOARD_RANK_UP | SYSTEM"
        varchar(150) title
        varchar(500) message
        tinyint is_read
        timestamp created_at
    }
```

| Bảng | Khóa & ràng buộc | Chỉ mục | Ghi chú |
| --- | --- | --- | --- |
| `challenges` | PK `id`; `UNIQUE(invite_code)`; `CHECK end_date >= start_date`; `CHECK status IN (...)` | `(host_user_id, status)`, `(status, start_date, end_date)` | Quyền sửa: `host_user_id = userId` trong JWT. |
| `challenge_participants` | PK `id`; `UNIQUE(challenge_id, user_id)`; FK `challenge_id → challenges.id` (CASCADE); `CHECK role_in_challenge IN (HOST, MEMBER)`; `CHECK status IN (ACTIVE, LEFT)` | `(user_id, status)`, `(linked_habit_id, status)` | Rời rồi tham gia lại: cập nhật lại bản ghi cũ, không tạo mới. Chỉ mục `linked_habit_id` phục vụ consumer tìm thử thách cần cộng XP. |
| `xp_ledger` | PK `id`; `UNIQUE(event_id, challenge_id)`; FK `challenge_id → challenges.id` (CASCADE); `CHECK delta_xp <> 0` | `(challenge_id, user_id)`, `(user_id, created_at DESC)` | Sổ cái bất biến (chỉ INSERT). Nguồn chuẩn để reconcile Redis `leaderboard:challenge:{id}`. |
| `processed_events` | PK `(event_id, consumer_group)` | `(processed_at)` | Consumer idempotent: INSERT trước khi xử lý, trùng khóa thì bỏ qua message. |
| `notifications` | PK `id`; `UNIQUE(user_id, ref_id, local_date, notif_type)`; `CHECK notif_type IN (...)` | `(user_id, is_read, created_at DESC)` | Với `STREAK_AT_RISK`: `ref_id = habit_id` → tối đa 1 nhắc/thói quen/ngày. |

---

## 6. Ánh xạ dữ liệu sang Redis và Kafka

| Thành phần | Key / Topic | Nguồn chuẩn (MySQL) | Ghi chú |
| --- | --- | --- | --- |
| Redis String/Hash | `profile:{userId}` (TTL 30 phút) | `auth_db.user_profiles` | Xóa key khi `PUT /profile/me`. |
| Redis String | `categories:active` (TTL 1 giờ) | `habit_db.categories` | Xóa key khi admin sửa danh mục. |
| Redis Sorted Set | `leaderboard:challenge:{challengeId}` (member = `userId`, score = tổng XP) | `SUM(xp_ledger.delta_xp) GROUP BY user_id` | Cập nhật bằng `ZINCRBY`; reconcile ghi đè toàn bộ key. |
| Kafka topic | `habit.checkin.completed.v1` (key = `userId`) | `habit_db.outbox_events` | Consumer: challenge-service. |
| Kafka topic | `habit.streak.at_risk.v1` (key = `userId`) | `habit_db.outbox_events` | Consumer: challenge-service (ghi `notifications`). |

Chi tiết payload xem [docs/api/websocket-and-events.md](../api/websocket-and-events.md).

---

## 7. Các quyết định khi đối chiếu tài liệu

| # | Điểm chưa thống nhất | Lựa chọn trong ERD | Lý do |
| --- | --- | --- | --- |
| 1 | Khóa chống nhắc trùng: luồng BF-09 ghi `UNIQUE(user_id, habit_id, local_date, type)`, bảng thiết kế ghi `UNIQUE(user_id, ref_id, local_date, notif_type)`. | Dùng `UNIQUE(user_id, ref_id, local_date, notif_type)` với quy ước `ref_id = habit_id` cho `STREAK_AT_RISK`. | Tương đương về nghiệp vụ, nhưng bảng `notifications` còn chứa thông báo thử thách nên cần cột tham chiếu chung. |
| 2 | `processed_events`: đặc tả ghi PK `event_id`, Phụ lục SQL ghi PK `(event_id, consumer_group)`. | PK `(event_id, consumer_group)`. | Cho phép nhiều consumer group (XP, thông báo) cùng xử lý một event mà vẫn idempotent. |
| 3 | `xp_ledger.reason` có ví dụ `STREAK_BONUS` tách riêng, nhưng `UNIQUE(event_id, challenge_id)` chỉ cho phép một dòng mỗi event mỗi thử thách. | Mỗi event ghi **một** dòng `DAILY_CHECK_IN` với `delta_xp = baseXp + streakBonusXp`; `MANUAL_ADJUSTMENT` dành cho điều chỉnh của admin. | Giữ nguyên ràng buộc chống cộng trùng. |
| 4 | `ai_recommendations.suggested_days`: Phụ lục SQL cho phép 1..127 (bitmask hoặc số ngày). | Quy ước là **số ngày/tuần 1..7**, `CHECK suggested_days BETWEEN 1 AND 7`. | Khớp trường `suggestedDaysPerWeek` của API và ví dụ trong Hồ sơ. |
| 5 | Các cột bổ sung có trong Phụ lục SQL nhưng không có ở bảng đặc tả (`habits.updated_at`, `habit_sessions.active_lock_key`, `outbox_events.retry_count`, `ai_recommendations.rationale`, `challenge_participants.left_at`, `challenges.updated_at`). | Giữ trong ERD. | Cần cho khóa phiên đơn, retry outbox và hiển thị lý do đề xuất. |
