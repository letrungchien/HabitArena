# HabitArena – API Contract (T006)

> **Task:** T006 – Thiết kế API contract và chuẩn response/error
> **Phiên bản:** v1.0 · **Ngày:** 15/12/2026 · **Người thực hiện:** Lê Trung Chiến
> **Đặc tả máy đọc được:** [`openapi.yaml`](./openapi.yaml) (OpenAPI 3.0.3)
> **Realtime & sự kiện:** [`websocket-and-events.md`](./websocket-and-events.md)
> **Liên quan:** [User story](../requirements/user-stories.md) · [ERD](../database/erd.md)

---

## 1. Quy ước chung

| Hạng mục | Quy ước |
| --- | --- |
| Base URL | `http://localhost:8080/api/v1` (luôn đi qua API Gateway) |
| WebSocket | `ws://localhost:8080/ws` (STOMP) |
| Định dạng | `application/json; charset=UTF-8`, tên trường `camelCase` |
| Xác thực | `Authorization: Bearer <accessToken>` cho mọi endpoint trừ `/auth/register`, `/auth/login`, `/auth/refresh` |
| Access token | JWT HS256, hạn **15 phút**, claims `sub` (userId), `role`, `iat`, `exp` |
| Refresh token | Chuỗi ngẫu nhiên, hạn **7 ngày**, lưu hash SHA-256 trong `refresh_tokens`, xoay vòng mỗi lần refresh |
| Thời gian | `date-time` luôn là UTC, ISO-8601 có hậu tố `Z`. `localDate` (`YYYY-MM-DD`) do server tính theo `timezoneIana` của người dùng |
| Id | Số nguyên 64-bit (`int64`) |
| Phân trang | `?page=0&size=20` (size tối đa 100); thông tin trang nằm trong `meta` |
| Truy vết | Header `X-Correlation-Id` (UUID). Gateway sinh nếu client không gửi, chuyển tiếp xuống service, ghi vào MDC log và trả lại trong response |
| Phiên bản | Tiền tố `/api/v1`; thay đổi phá vỡ tương thích sẽ dùng `/api/v2` |

### 1.1. Response thành công

```json
{
  "success": true,
  "data": { "...": "..." },
  "meta": {
    "timestampUtc": "2026-12-30T14:10:00Z",
    "correlationId": "9f2a1c3d-5b7e-4f10-8a2b-1c2d3e4f5a6b"
  }
}
```

Danh sách có phân trang bổ sung `page`, `size`, `totalElements`, `totalPages` vào `meta`. Các endpoint trả `204 No Content` không có body.

### 1.2. Response lỗi

```json
{
  "success": false,
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "Dữ liệu không hợp lệ.",
    "details": [ { "field": "targetValue", "message": "phải lớn hơn 0" } ]
  },
  "meta": {
    "timestampUtc": "2026-12-30T14:10:00Z",
    "correlationId": "9f2a1c3d-5b7e-4f10-8a2b-1c2d3e4f5a6b"
  }
}
```

- `code` là hằng số ổn định để frontend rẽ nhánh xử lý; `message` là tiếng Việt, hiển thị trực tiếp trên toast.
- `details` chỉ có với lỗi validation hoặc khi cần thêm ngữ cảnh (ví dụ `activeSessionId` khi `SESSION_CONFLICT`).
- Không bao giờ trả stack trace hay thông điệp SQL ra ngoài.

---

## 2. Định tuyến qua API Gateway

| Đường dẫn (sau `/api/v1`) | Service đích | Cổng nội bộ |
| --- | --- | --- |
| `/auth/**`, `/profile/**`, `/admin/users/**` | auth-service | 8081 |
| `/categories/**`, `/admin/categories/**`, `/habits/**`, `/sessions/**`, `/ai-coach/**` | habit-service | 8082 |
| `/challenges/**`, `/admin/challenges/**`, `/notifications/**` | challenge-service | 8083 |
| `/ws` (WebSocket, ngoài `/api/v1`) | challenge-service | 8083 |
| `/internal/**` | **Bị chặn ở Gateway** – chỉ gọi service-to-service trong mạng Docker | – |

Gateway kiểm tra chữ ký và hạn JWT ở biên, rồi chuyển tiếp header `Authorization` và `X-Correlation-Id`. Mỗi service vẫn tự xác thực JWT và kiểm tra vai trò/quyền sở hữu (defense in depth).

---

## 3. Chuẩn mã lỗi

| HTTP | `error.code` | Tình huống |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | Thiếu trường, sai định dạng, `targetValue <= 0`, lịch rỗng, ngày sai |
| 400 | `INVALID_TIMEZONE` | Mã múi giờ không thuộc IANA tz database |
| 400 | `INVALID_STATE_TRANSITION` | Chuyển trạng thái habit/session sai luật (ví dụ resume khi đang RUNNING) |
| 400 | `CATEGORY_NOT_AVAILABLE` | Danh mục không tồn tại hoặc đã ẩn |
| 400 | `HABIT_NOT_DUE_TODAY` | Check-in thói quen không có lịch hôm nay |
| 400 | `INVALID_LINKED_HABIT` | Thói quen gắn vào thử thách không phải của mình hoặc không ACTIVE |
| 400 | `INSUFFICIENT_HISTORY` | Chưa đủ dữ liệu 7 ngày để AI phân tích |
| 401 | `UNAUTHORIZED` | Thiếu JWT hoặc JWT sai chữ ký |
| 401 | `TOKEN_EXPIRED` | Access token hết hạn → frontend gọi `/auth/refresh` |
| 401 | `INVALID_CREDENTIALS` | Sai email hoặc mật khẩu |
| 401 | `INVALID_REFRESH_TOKEN` | Refresh token không tồn tại, hết hạn hoặc đã thu hồi |
| 403 | `FORBIDDEN` | Không đủ vai trò (ví dụ gọi `/admin/**`) |
| 403 | `ACCOUNT_DISABLED` | Tài khoản bị khóa |
| 403 | `NOT_RESOURCE_OWNER` | Thao tác trên habit/session/đề xuất/thử thách của người khác |
| 403 | `HOST_ROLE_REQUIRED` | MEMBER tạo thử thách |
| 403 | `NOT_CHALLENGE_MEMBER` | Xem thử thách/leaderboard khi không phải thành viên |
| 404 | `RESOURCE_NOT_FOUND` | Không tìm thấy tài nguyên |
| 404 | `INVITE_CODE_NOT_FOUND` | Mã mời sai hoặc đã bị thay |
| 409 | `EMAIL_ALREADY_EXISTS` | Email đã đăng ký |
| 409 | `CATEGORY_ALREADY_EXISTS` | Trùng tên/slug danh mục |
| 409 | `CANNOT_CHANGE_OWN_ROLE` | Admin tự đổi vai trò của chính mình |
| 409 | `HABIT_ARCHIVED` | Sửa thói quen đã lưu trữ |
| 409 | `HABIT_NOT_ACTIVE` | Start phiên/check-in thói quen PAUSED hoặc ARCHIVED |
| 409 | `SESSION_CONFLICT` | Đã có phiên RUNNING/PAUSED cho thói quen |
| 409 | `SESSION_EXPIRED` | Finish phiên đã quá `expiresAt` |
| 409 | `CHECKIN_ALREADY_EXISTS` | Đã check-in trong ngày địa phương (gửi lặp/đồng thời) |
| 409 | `ALREADY_JOINED_CHALLENGE` | Tham gia thử thách đã là thành viên |
| 409 | `CHALLENGE_CLOSED` | Thử thách đã COMPLETED/CANCELLED |
| 409 | `HOST_CANNOT_LEAVE` | Host rời thử thách của chính mình |
| 409 | `RECOMMENDATION_ALREADY_RESOLVED` | Xác nhận/từ chối đề xuất đã xử lý |
| 422 | `AI_RESPONSE_INVALID` | AI trả JSON sai cấu trúc hoặc ngoài giới hạn (không lưu) |
| 503 | `AI_PROVIDER_UNAVAILABLE` | LLM timeout, lỗi mạng, hết quota |
| 503 | `SERVICE_UNAVAILABLE` | Service đích không phản hồi (Gateway trả về) |
| 500 | `INTERNAL_ERROR` | Lỗi không lường trước (đã ghi log kèm correlationId) |

---

## 4. Danh mục endpoint

Quyền: **Public** = không cần token · **User** = mọi người dùng đã đăng nhập · **Owner** = chỉ chủ sở hữu tài nguyên · **Host** = `CHALLENGE_HOST`/`SYSTEM_ADMIN` và là chủ thử thách · **Member** = host hoặc thành viên thử thách · **Admin** = `SYSTEM_ADMIN`.

### 4.1. auth-service

| Method | Endpoint | Quyền | Mô tả | Story |
| --- | --- | --- | --- | --- |
| POST | `/auth/register` | Public | Đăng ký, trả luôn token | US-02.1 |
| POST | `/auth/login` | Public | Đăng nhập | US-02.2 |
| POST | `/auth/refresh` | Public | Đổi refresh token lấy cặp mới | US-02.3 |
| POST | `/auth/logout` | User | Thu hồi refresh token | US-02.4 |
| GET | `/profile/me` | User | Xem hồ sơ | US-03.1 |
| PUT | `/profile/me` | User | Sửa hồ sơ, múi giờ, nhắc nhở | US-03.1 – 03.3 |
| GET | `/admin/users` | Admin | Danh sách người dùng | US-02.6 |
| PATCH | `/admin/users/{userId}/role` | Admin | Đổi vai trò | US-02.6 |

### 4.2. habit-service

| Method | Endpoint | Quyền | Mô tả | Story |
| --- | --- | --- | --- | --- |
| GET | `/categories` | User | Danh mục đang hoạt động | US-04.1 |
| GET | `/admin/categories` | Admin | Tất cả danh mục | US-04.6 |
| POST | `/admin/categories` | Admin | Tạo danh mục | US-04.6 |
| PUT | `/admin/categories/{categoryId}` | Admin | Sửa / ẩn danh mục | US-04.6 |
| GET | `/habits` | User | Danh sách thói quen (lọc `status`, `categoryId`, `todayOnly`) | US-04.2, US-04.5 |
| POST | `/habits` | User | Tạo thói quen + lịch | US-04.1 |
| GET | `/habits/{habitId}` | Owner | Chi tiết | US-04.2 |
| PUT | `/habits/{habitId}` | Owner | Sửa | US-04.3 |
| PATCH | `/habits/{habitId}/status` | Owner | Pause / resume / archive | US-04.4 |
| POST | `/habits/{habitId}/sessions/start` | Owner | Bắt đầu phiên | US-05.1 |
| GET | `/habits/{habitId}/sessions/active` | Owner | Phiên đang mở (khôi phục đồng hồ) | US-05.3 |
| POST | `/sessions/{sessionId}/pause` | Owner | Tạm dừng | US-05.2 |
| POST | `/sessions/{sessionId}/resume` | Owner | Tiếp tục | US-05.2 |
| POST | `/sessions/{sessionId}/finish` | Owner | Hoàn thành, tùy chọn auto check-in | US-05.4 |
| POST | `/sessions/{sessionId}/cancel` | Owner | Hủy phiên | US-05.5 |
| POST | `/habits/{habitId}/check-ins` | Owner | Check-in hôm nay | US-06.1, US-06.2 |
| GET | `/habits/{habitId}/check-ins` | Owner | Lịch sử check-in | US-06.4 |
| GET | `/habits/{habitId}/progress` | Owner | Streak, tỷ lệ hoàn thành, dữ liệu biểu đồ | US-06.3, US-06.4 |
| POST | `/ai-coach/habits/{habitId}/analyze` | Owner | AI đề xuất mục tiêu 7 ngày | US-10.1 |
| GET | `/ai-coach/recommendations` | User | Lịch sử đề xuất | US-10.2 |
| POST | `/ai-coach/recommendations/{recommendationId}/confirm` | Owner | Áp dụng đề xuất | US-10.2 |
| POST | `/ai-coach/recommendations/{recommendationId}/reject` | Owner | Từ chối đề xuất | US-10.2 |

### 4.3. challenge-service

| Method | Endpoint | Quyền | Mô tả | Story |
| --- | --- | --- | --- | --- |
| GET | `/challenges` | User | Thử thách của tôi (`scope=hosted|joined|all`) | US-07.5 |
| POST | `/challenges` | Host | Tạo thử thách | US-07.1 |
| POST | `/challenges/join` | User | Tham gia bằng mã mời | US-07.3 |
| GET | `/challenges/{challengeId}` | Member | Chi tiết (mã mời chỉ host thấy) | US-07.5 |
| PUT | `/challenges/{challengeId}` | Host | Sửa thử thách | US-07.2 |
| POST | `/challenges/{challengeId}/cancel` | Host | Hủy thử thách | US-07.2 |
| POST | `/challenges/{challengeId}/invite-code` | Host | Tạo mã mời mới | US-07.2 |
| POST | `/challenges/{challengeId}/leave` | Member | Rời thử thách | US-07.4 |
| GET | `/challenges/{challengeId}/participants` | Member | Thành viên + tiến độ | US-07.5 |
| PATCH | `/challenges/{challengeId}/participants/me` | Member | Đổi thói quen gắn kèm | US-07.3 |
| GET | `/challenges/{challengeId}/leaderboard` | Member | Bảng xếp hạng | US-08.2 |
| POST | `/admin/challenges/{challengeId}/leaderboard/reconcile` | Admin | Đối soát Redis từ MySQL | US-08.3 |
| GET | `/notifications` | User | Danh sách thông báo | US-09.3 |
| GET | `/notifications/unread-count` | User | Số chưa đọc | US-09.3 |
| PATCH | `/notifications/{notificationId}/read` | Owner | Đánh dấu đã đọc | US-09.3 |
| PATCH | `/notifications/read-all` | User | Đánh dấu tất cả đã đọc | US-09.3 |

### 4.4. API nội bộ (service-to-service, không qua Gateway)

Không nằm trong `openapi.yaml` công khai. Gọi trong mạng `habitarena-net`, kèm header `X-Internal-Token` (secret dùng chung lấy từ biến môi trường).

| Service | Method | Endpoint | Người gọi | Mục đích |
| --- | --- | --- | --- | --- |
| habit-service | GET | `/internal/habits/{habitId}?userId={userId}` | challenge-service | Kiểm tra `linkedHabitId` thuộc người dùng và ACTIVE khi join |
| auth-service | GET | `/internal/users/summaries?ids=1,2,3` | challenge-service | Lấy `displayName`, `avatarUrl` cho danh sách thành viên/leaderboard (cache Redis) |
| auth-service | GET | `/internal/users/reminder-candidates?utcHour={h}` | habit-service (scheduler) | Lấy người dùng bật nhắc có giờ địa phương hiện tại == `reminderHour`, kèm `timezoneIana` |

---

## 5. Ví dụ request/response trọng tâm

### 5.1. Check-in – `POST /api/v1/habits/12/check-ins` → `201`

```json
// Request
{ "achievedValue": 30, "sessionId": 502, "note": "Đọc xong 2 chương Clean Architecture" }

// Response
{
  "success": true,
  "data": {
    "id": 901, "habitId": 12, "sessionId": 502,
    "localDate": "2026-12-30", "achievedValue": 30, "completed": true,
    "checkedInAtUtc": "2026-12-30T14:10:05Z", "note": "Đọc xong 2 chương Clean Architecture",
    "currentStreak": 6, "bestStreak": 10, "completionRate7d": 0.86,
    "eventId": "7c1e2a90-4b3f-4e11-9c2a-1a2b3c4d5e6f"
  },
  "meta": { "timestampUtc": "2026-12-30T14:10:05Z", "correlationId": "9f2a1c3d-..." }
}
```

Gửi lại cùng ngày → `409 CHECKIN_ALREADY_EXISTS`.

### 5.2. Bắt đầu phiên khi đã có phiên mở → `409`

```json
{
  "success": false,
  "error": {
    "code": "SESSION_CONFLICT",
    "message": "Thói quen này đang có một phiên chưa kết thúc.",
    "details": [ { "field": "activeSessionId", "message": "502" } ]
  },
  "meta": { "timestampUtc": "2026-12-30T13:00:00Z", "correlationId": "..." }
}
```

### 5.3. AI Coach – `POST /api/v1/ai-coach/habits/12/analyze` → `201`

```json
{
  "success": true,
  "data": {
    "id": 44, "habitId": 12, "status": "PENDING_CONFIRMATION",
    "summaryText": "7 ngày qua bạn hoàn thành 5/7 ngày với thời lượng trung bình 24 phút.",
    "currentTarget": 30, "suggestedTarget": 25, "suggestedDaysPerWeek": 6,
    "rationale": "Giảm nhẹ mục tiêu xuống 25 phút giúp giữ nhịp đều và giảm nguy cơ đứt chuỗi cuối tuần.",
    "createdAt": "2026-12-30T14:20:00Z", "confirmedAt": null
  },
  "meta": { "timestampUtc": "2026-12-30T14:20:00Z", "correlationId": "..." }
}
```

---

## 6. Xem Swagger UI

**Cách nhanh (không cần chạy backend):**

```bash
docker run --rm -p 8090:8080 -e SWAGGER_JSON=/spec/openapi.yaml \
  -v "$(pwd)/docs/api:/spec" swaggerapi/swagger-ui
# Mở http://localhost:8090
```

Hoặc dán nội dung `openapi.yaml` vào <https://editor.swagger.io>.

**Kiểm tra cú pháp:**

```bash
npx @redocly/cli lint docs/api/openapi.yaml
```

**Khi đã code (T073):** thêm `springdoc-openapi` vào từng service; đặt file này làm nguồn chuẩn và dùng test hợp đồng (hoặc so sánh với `/v3/api-docs`) để phát hiện lệch giữa code và contract. Frontend có thể sinh type TypeScript bằng `npx openapi-typescript docs/api/openapi.yaml -o frontend/src/types/api.d.ts`.

---

## 7. Các quyết định khi đối chiếu tài liệu

| # | Điểm chưa thống nhất | Lựa chọn | Lý do |
| --- | --- | --- | --- |
| 1 | Sơ đồ kiến trúc trong Đặc tả ghi `/api/auth`, `/api/habits`…; Hồ sơ ghi `/api/v1/...`; `docker-compose.yml` đặt `NEXT_PUBLIC_API_BASE_URL=http://localhost:8080/api`. | Dùng `/api/v1`. | Có phiên bản ngay từ đầu. Khi làm frontend (T008) chỉ cần đặt biến môi trường thành `.../api/v1`; PR này không sửa cấu hình. |
| 2 | Đặc tả không nói người dùng trở thành `CHALLENGE_HOST` bằng cách nào. | Thêm `GET /admin/users` và `PATCH /admin/users/{userId}/role` cho admin. | Cần một đường hợp lệ để có tài khoản Host cho TC-02/TC-09 và demo. |
| 3 | README của scaffold nhắc rate limiting ở Gateway và Spring AI trong challenge-service. | Không đưa vào contract: rate limiting thuộc Giai đoạn 2; AI Coach nằm ở habit-service. | Theo phạm vi của tài liệu Đặc tả. |
| 4 | Hồ sơ chỉ liệt kê `confirm` cho đề xuất AI. | Thêm `reject` và `GET /ai-coach/recommendations`. | Màn hình AI Coach có nút "Từ chối" và cần lịch sử. |
| 5 | Hồ sơ ghi `/challenges/{id}/reconcile` cho admin. | Dùng `/admin/challenges/{challengeId}/leaderboard/reconcile`. | Gom endpoint quản trị dưới `/admin` để Gateway/Security cấu hình theo một tiền tố. |
| 6 | Thử thách cần biết check-in nào được tính XP. | Bắt buộc `linkedHabitId` khi join; consumer cộng XP cho thử thách có `linked_habit_id = habitId`. | Dùng đúng cột `challenge_participants.linked_habit_id` đã có trong ERD. |
| 7 | Bổ sung nhỏ để màn hình chạy được: `/sessions/{id}/cancel`, `/habits/{id}/progress`, `/challenges/{id}/cancel`, `/challenges/{id}/invite-code`, `/challenges/{id}/participants/me`, `/notifications/unread-count`. | Đưa vào contract. | Mỗi endpoint phục vụ trực tiếp một trạng thái/màn hình đã có trong đặc tả (CANCELLED, biểu đồ tiến độ, chuông thông báo…). |
