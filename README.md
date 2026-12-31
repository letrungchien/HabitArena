# HabitArena

**HabitArena** là nền tảng thử thách và xây dựng thói quen, được tổ chức theo kiến trúc **Monorepo** kết hợp **Microservices** và **Database-per-Service**.

> **Trạng thái hiện tại:** Khởi tạo cấu trúc nền tảng (project scaffolding). Chưa triển khai logic nghiệp vụ, API CRUD, xác thực JWT, Kafka consumer/producer, WebSocket handler hay Spring AI.

---

## 1. Công nghệ sử dụng

- **Frontend:** Next.js, React, TypeScript, Tailwind CSS, Axios, WebSocket Client (`@stomp/stompjs`)
- **Backend:** Java 21, Spring Boot 3, Spring Cloud Gateway, Spring Security 6, Spring Data JPA / Hibernate, JWT + BCrypt, Maven
- **Infrastructure:** MySQL 8, Redis 7, Apache Kafka (KRaft), Spring WebSocket (STOMP), Spring AI, Docker / Docker Compose, GitHub Actions

---

## 2. Cấu trúc dự án

```text
HabitArena/
├── frontend/                     # Ứng dụng web Next.js + TypeScript + Tailwind CSS
├── backend/
│   ├── api-gateway/              # Spring Cloud Gateway (port 8080, Reactive WebFlux)
│   ├── auth-service/             # Dịch vụ xác thực & định danh (port 8081, DB: auth_db)
│   ├── habit-service/            # Dịch vụ quản lý thói quen & AI coaching (port 8082, DB: habit_db)
│   └── challenge-service/        # Dịch vụ thử thách, realtime STOMP & AI (port 8083, DB: challenge_db)
├── infrastructure/
│   ├── docker/                   # Tài liệu & cấu hình bổ trợ Docker
│   ├── mysql/init/               # Script khởi tạo 3 DB tách biệt & 3 user phân quyền riêng
│   ├── redis/                    # Cấu hình Redis 7 cơ bản
│   └── kafka/                    # Ghi chú cấu hình Kafka KRaft
├── docs/
│   ├── architecture/             # Sơ đồ và tài liệu kiến trúc
│   ├── database/                 # Thiết kế lược đồ cơ sở dữ liệu
│   ├── api/                      # Hợp đồng API (OpenAPI / specs)
│   └── decisions/                # Architecture Decision Records (ADRs)
├── scripts/                      # Script tự động hóa cục bộ
├── .github/workflows/            # GitHub Actions CI pipeline
├── .gitignore
├── .env.example
├── docker-compose.yml
└── README.md
```

---

## 3. Vai trò từng thành phần

| Thành phần | Port mặc định | Cơ sở dữ liệu | Trách nhiệm chính |
| --- | --- | --- | --- |
| `frontend` | `3000` | Không | Giao diện người dùng Next.js, gọi API qua Gateway bằng Axios và nhận sự kiện realtime qua STOMP WebSocket |
| `api-gateway` | `8080` | Không | Điểm vào duy nhất (entry point), định tuyến request, rate limiting với Redis, kiểm tra JWT ở biên |
| `auth-service` | `8081` | `auth_db` | Quản lý tài khoản, đăng ký/đăng nhập, mã hóa BCrypt, cấp/thu hồi JWT, lưu phiên/blacklist trên Redis, phát sự kiện Kafka |
| `habit-service` | `8082` | `habit_db` | Quản lý thói quen, check-in hằng ngày, streak, tác vụ định kỳ, cache Redis, sự kiện Kafka và nền tảng Spring AI |
| `challenge-service` | `8083` | `challenge_db` | Quản lý thử thách cộng đồng, bảng xếp hạng (Redis), cập nhật realtime qua Spring WebSocket (STOMP), sự kiện Kafka và nền tảng Spring AI |

---

## 4. Nguyên tắc kiến trúc cốt lõi

1. **Độc lập từng service:** Mỗi thành phần trong `backend/` có `pom.xml`, `application.yml`, `Dockerfile` và package root riêng (`com.habitarena.<service>`), có thể build và chạy độc lập.
2. **Database-per-Service:** 3 database (`auth_db`, `habit_db`, `challenge_db`) được phân quyền bằng 3 tài khoản MySQL tách biệt (`habitarena_auth`, `habitarena_habit`, `habitarena_challenge`). Không service nào truy cập trực tiếp database của service khác.
3. **Cấu trúc phân tầng chuẩn:** Các business service sử dụng các package `config`, `controller`, `service`, `repository`, `entity`, `dto`, `mapper`, `exception`, `security`, `event`, `scheduler`.

---

## 5. Cách khởi chạy dự kiến

### Bước 1: Chuẩn bị biến môi trường

```bash
cp .env.example .env
```

Cập nhật các giá trị mật khẩu và secret mẫu trong `.env` (không commit `.env` lên Git).

### Bước 2: Khởi chạy hạ tầng cục bộ (MySQL 8, Redis 7, Kafka KRaft)

```bash
docker compose up -d
```

### Bước 3: Build và chạy từng Backend service (yêu cầu JDK 21 & Maven 3.9+)

```bash
cd backend/api-gateway && mvn clean package
cd backend/auth-service && mvn clean package
cd backend/habit-service && mvn clean package
cd backend/challenge-service && mvn clean package
```

Khởi chạy riêng lẻ trong quá trình phát triển:

```bash
cd backend/auth-service && mvn spring-boot:run
```

### Bước 4: Cài đặt và chạy Frontend (yêu cầu Node.js 22+)

```bash
cd frontend
npm install
npm run dev
```

### Chạy toàn bộ hệ thống bằng Docker Compose (khi đã sẵn sàng triển khai)

```bash
docker compose --profile app up -d --build
```

---

## 6. Cấu hình môi trường, secrets và log

**Spring profile** (giống nhau ở cả 4 service backend):

| Profile | Khi nào dùng | Đặc điểm |
| --- | --- | --- |
| `dev` (mặc định) | Chạy trên máy bằng IntelliJ hoặc `mvn spring-boot:run` | Tự đọc file `.env` ở gốc repo (ví dụ `AUTH_DB_PORT=3307`), kết nối `localhost`, log `DEBUG`, health hiện chi tiết |
| `docker` | Chạy trong `docker compose --profile app` (Dockerfile đặt sẵn) | Kết nối hạ tầng theo tên service (`mysql`, `redis`, `kafka:29092`), log `INFO` |

**Secrets:** chỉ commit `.env.example` với giá trị giả. Giá trị thật để trong `.env` (đã bị `.gitignore` chặn). Tạo secret ngẫu nhiên:

```bash
openssl rand -base64 48   # dùng cho JWT_SECRET và INTERNAL_API_TOKEN
```

**Health check:** `GET /actuator/health` (tổng), `/actuator/health/liveness`, `/actuator/health/readiness`, `/actuator/info` trên từng service. Docker tự đánh dấu container `unhealthy` khi health không `UP`.

**Log và correlationId:** mỗi request có mã `X-Correlation-Id` (frontend hoặc Gateway sinh), được chuyển tiếp qua các service và in trong mọi dòng log:

```text
INFO [9f2a1c3d-5b7e-4f10-8a2b-1c2d3e4f5a6b] ... 
```

Xem toàn bộ log của một request: `docker compose logs -f | grep <correlationId>`.

**Cache Redis:** MySQL là nguồn chuẩn, Redis chỉ giữ bản sao có TTL. Cấu hình ở `CacheConfig` của từng service.

| Key | TTL | Bị xóa khi | Khi Redis lỗi |
| --- | --- | --- | --- |
| `profile:{userId}` (auth-service) | 30 phút | `PUT /profile/me`, admin đổi vai trò | Đọc MySQL |
| `categories:active` (habit-service) | 1 giờ | Admin sửa danh mục (API chưa có, khi làm phải xóa key này) | Đọc MySQL |
| `user-summary:{userId}` (challenge-service) | 5 phút | Tự hết hạn, nên tên mới có thể hiện trễ tới 5 phút | Gọi auth-service |
| `leaderboard:challenge:{id}` (challenge-service) | Không có | Đối soát ghi đè | Tính từ `xp_ledger` |

Redis tắt thì `/actuator/health` báo `DOWN` nhưng `readiness` vẫn `UP` vì service vẫn phục vụ được. Ở profile `dev`, log `DEBUG` ghi `Cache hit` hoặc `Cache miss` cho mỗi lần đọc.

**Phiên bấm giờ (habit-service):** mỗi thói quen có tối đa một phiên đang mở, chặn bằng cột `active_lock_key` trong MySQL. Phiên dài tối đa 4 giờ (`habitarena.session.max-duration`). Job chạy mỗi phút (`habitarena.session.expiry-cron`) chuyển phiên bị bỏ quên sang `EXPIRED`, đoạn đang chạy chưa chốt thì không được cộng. Tạm dừng hoặc lưu trữ thói quen sẽ huỷ phiên đang mở của thói quen đó.

**Check-in và ngày địa phương (habit-service):** ngày check-in (`local_date`) do server tính từ giờ UTC và múi giờ IANA trong JWT của người dùng, client không gửi ngày. Mọi chỗ cần "hôm nay" đều dùng `LocalDateResolver`. Mỗi thói quen có tối đa một check-in mỗi ngày địa phương, chặn bằng `UNIQUE (habit_id, local_date)` trong MySQL. Đổi múi giờ có hiệu lực từ access token kế tiếp và không làm thay đổi các check-in đã ghi.

**Chuỗi và tỷ lệ hoàn thành (habit-service):** chuỗi đếm các ngày đến lịch đạt mục tiêu liên tiếp. Ngày không có lịch không làm đứt chuỗi, còn bỏ lỡ một ngày đến lịch thì chuỗi về 0, kể cả khi thói quen đang tạm dừng. Mỗi thói quen được khôi phục chuỗi đúng một lần (`POST /habits/{habitId}/streak/restore`): lần đứt gần nhất được bỏ qua, nhưng ngày bỏ lỡ vẫn tính vào tỷ lệ hoàn thành. Cột `habits.current_streak` chỉ được cập nhật lúc check-in, nên khi đọc phải dùng `Habit.currentStreakOn` thay vì lấy thẳng giá trị trong cột. Tỷ lệ hoàn thành là số ngày đạt mục tiêu chia cho số ngày đến lịch trong 7 hoặc 30 ngày gần nhất, tính cả hôm nay.

**Sự kiện Kafka:** habit-service phát event, challenge-service nhận. Message là JSON có `eventId`, `eventType`, `payloadVersion`, `occurredAtUtc` và `payload`; danh sách topic ở `infrastructure/kafka/README.md`. Event được ghi vào bảng `outbox_events` cùng transaction với dữ liệu nghiệp vụ, sau đó job chạy mỗi giây (`habitarena.outbox.relay-cron`) gửi lên Kafka và đánh dấu `PUBLISHED`. Kafka tắt thì event vẫn ở trạng thái `NEW` và được gửi khi Kafka chạy lại. Event bị Kafka từ chối quá 10 lần thử lại thì thành `FAILED`, cần xem thủ công. Header `X-Correlation-Id` của message là mã truy vết của request đã tạo event. Consumer gặp lỗi tạm thời thì thử lại tới khi được, gặp message sai định dạng hoặc thiếu dữ liệu thì ghi log lỗi rồi bỏ qua.

**Thử thách (challenge-service):** mọi người dùng đều tạo được, mỗi người tối đa 3 thử thách chưa kết thúc (ADR-0002). Trạng thái đi theo ngày `UPCOMING` → `ACTIVE` → `COMPLETED` tại nửa đêm theo múi giờ của host lúc tạo (`challenges.timezone_iana`); job chạy mỗi 15 phút (`habitarena.challenge.status-cron`) để lưu lại. Khi tham gia, challenge-service hỏi habit-service (`GET /internal/habits/{habitId}?userId=`) để chắc chắn thói quen đang hoạt động và thuộc người đó; habit-service không phản hồi thì trả 503. Người đã rời tham gia lại thì được giữ XP cũ. Sau khi tham gia hoặc rời, bảng xếp hạng được dựng lại ngay.

**Cộng XP (challenge-service):** mỗi check-in được cộng XP cho mọi thử thách mà người dùng đang tham gia và đã gắn thói quen đó, nếu ngày check-in nằm trong thời hạn thử thách và thử thách chưa bị hủy. Điều kiện này xét theo ngày chứ không theo cột `status`, để người ở múi giờ khác host và event đến trễ vẫn được tính. Trong một thử thách, mỗi người chỉ được cộng XP một lần mỗi ngày, tính check-in đến trước. Kafka có thể giao một event nhiều lần, nên `processed_events` và `UNIQUE (event_id, challenge_id)` trên `xp_ledger` đảm bảo chỉ cộng một lần. `xp_ledger` chỉ thêm dòng mới và là nguồn chuẩn của điểm. `outbox_events` đã gửi và `processed_events` được dọn sau 30 ngày.

**Bảng xếp hạng (challenge-service):** `GET /challenges/{challengeId}/leaderboard` đọc điểm từ Redis Sorted Set. Trên bảng là các thành viên `ACTIVE`, kể cả người chưa có XP; bằng điểm thì cùng hạng. Redis lỗi hoặc chưa có bảng thì tính từ `xp_ledger` và trả `source = MYSQL_FALLBACK`. Sau mỗi lần cộng XP, service đọc lại tổng điểm từ MySQL rồi ghi vào Redis thay vì cộng dồn bằng `ZINCRBY`, nên event lặp không làm sai điểm. Key `leaderboard:challenge:{id}:version` chặn điểm cũ ghi đè lên điểm mới khi nhiều luồng cùng ghi. Job đối soát chạy mỗi giờ (`habitarena.leaderboard.reconcile-cron`) cho các thử thách `ACTIVE`; admin có thể gọi `POST /admin/challenges/{challengeId}/leaderboard/reconcile`. Tên hiển thị lấy từ auth-service, không lấy được thì hiện "Thành viên".

**Nhắc giữ chuỗi (habit-service):** job chạy mỗi 30 phút (`habitarena.reminder.cron`, giờ UTC), hỏi auth-service những người đang ở đúng giờ nhắc của họ, rồi ghi event nhắc cho từng thói quen đến lịch hôm nay, còn chuỗi và chưa check-in. `eventId` cố định `rem-{userId}-{habitId}-{ngày địa phương}` cùng `UNIQUE (event_id)` đảm bảo mỗi thói quen chỉ được nhắc một lần mỗi ngày.

**AI Coach (habit-service):** `POST /ai-coach/habits/{habitId}/analyze` gửi số liệu tổng hợp 7 ngày qua cho mô hình AI và lưu một đề xuất chờ xác nhận. Thói quen chỉ đổi khi người dùng gọi `POST /ai-coach/recommendations/{id}/confirm`. Cấu hình bằng `SPRING_AI_BASE_URL`, `SPRING_AI_API_KEY`, `SPRING_AI_MODEL` trong `.env`, dùng được với mọi nhà cung cấp có API kiểu OpenAI. Chưa cấu hình thì service vẫn chạy và riêng việc phân tích trả 503.

- Dữ liệu gửi đi chỉ gồm các trường trong `CoachStats` (đơn vị, mục tiêu, số ngày, giá trị trung bình, chuỗi). Không gửi tên thói quen, ghi chú, email hay mã người dùng.
- Mỗi lần gọi chờ tối đa 10 giây (`habitarena.ai.timeout`, phải ngắn hơn 12 giây của Gateway) và không tự gọi lại. AI lỗi hoặc quá giờ thì trả 503 `AI_PROVIDER_UNAVAILABLE`.
- Đề xuất phải đủ trường, mục tiêu trong khoảng 50% đến 150% mục tiêu hiện tại, 1 đến 7 ngày mỗi tuần. Sai thì trả 422 `AI_RESPONSE_INVALID` và không lưu gì. AI chỉ đề xuất số ngày, còn server chọn thứ cụ thể (`suggestedDays`).
- Mỗi người dùng phân tích tối đa 5 lần mỗi ngày địa phương (`habitarena.ai.daily-limit`, đếm trong bảng `ai_daily_usage`), quá thì trả 429 `AI_DAILY_LIMIT_REACHED`. Lần gặp 503 không bị tính lượt.
- Xác nhận bị từ chối với 409 `RECOMMENDATION_OUTDATED` khi thói quen đã đổi hoặc có đề xuất mới hơn, và `STREAK_WOULD_BREAK` khi lịch mới làm đứt chuỗi đang có.

**Thông báo (challenge-service):** bảng `notifications` lưu hai loại đang được tạo: `STREAK_AT_RISK` từ event nhắc giữ chuỗi và `CHALLENGE_CHECKIN` cho các thành viên khác khi có người check-in được cộng XP. `UNIQUE (user_id, ref_id, local_date, notif_type)` đảm bảo mỗi thói quen chỉ có một nhắc nhở mỗi ngày, kể cả khi Kafka giao lặp. Event nhắc tới khi ngày địa phương đã qua thì bị bỏ. Loại `LEADERBOARD_RANK_UP` có trong API contract nhưng chưa được tạo.

**Realtime (WebSocket STOMP):** client nối vào `ws://localhost:8080/ws` qua Gateway, gửi `Authorization: Bearer <accessToken>` trong frame `CONNECT`. Các kênh:

| Kênh | Ai nghe được | Message |
| --- | --- | --- |
| `/topic/challenges/{id}/leaderboard` | Host, thành viên `ACTIVE` | `LEADERBOARD_UPDATED` |
| `/topic/challenges/{id}/activity` | Host, thành viên `ACTIVE` | `MEMBER_CHECKED_IN` |
| `/user/queue/notifications` | Chính người dùng | `NOTIFICATION_CREATED` |

Client không được gửi message, và kênh ngoài danh sách bị từ chối. Khi bị từ chối, server gửi frame `ERROR` có header `message` là mã lỗi (`TOKEN_EXPIRED`, `UNAUTHORIZED`, `NOT_CHALLENGE_MEMBER`, `FORBIDDEN`) rồi đóng kết nối. Token chỉ được kiểm tra lúc kết nối, còn quyền xem thử thách được kiểm tra lúc subscribe; người rời thử thách bị ngắt kênh ngay. Message chỉ được đẩy một lần sau khi đã lưu MySQL và không được gửi lại cho người đang mất mạng, nên REST luôn là nguồn đúng. Danh sách kết nối nằm trong bộ nhớ, vì vậy chỉ chạy một instance challenge-service.

Phía web dùng `frontend/src/lib/realtime.ts`: tự nối lại sau 2, 4, 8, 16 rồi mỗi 30 giây, refresh token khi hết hạn, subscribe lại các kênh, và gọi `onResync` để màn hình đọc lại dữ liệu qua REST.

## 7. Phân quyền

**Vai trò tài khoản** chỉ có 2 giá trị (ADR-0002): `MEMBER` (mọi người dùng) và `SYSTEM_ADMIN` (quản trị hệ thống).

- `/api/v1/admin/**` chỉ dành cho `SYSTEM_ADMIN`. Kiểm tra 2 lớp: Gateway và từng service. `MEMBER` nhận `403 FORBIDDEN`.
- Quyền trên dữ liệu (chủ thói quen, host thử thách) là quyền sở hữu, kiểm tra trong service bằng `AccessGuard`
  (`requireOwner`, `requireHost`). Người không phải chủ nhận `403 NOT_RESOURCE_OWNER`. Admin cũng không sửa dữ liệu
  cá nhân của người khác qua API thành viên.
- Đổi vai trò có hiệu lực ở lần làm mới token kế tiếp (access token cũ sống tối đa 15 phút).

**Tạo quản trị viên đầu tiên** (chỉ làm một lần, sau đó dùng `PATCH /api/v1/admin/users/{userId}/role`):

```bash
# Đăng ký tài khoản bình thường trên web trước, rồi nâng quyền trong MySQL
docker compose exec mysql mysql -u root -p auth_db -e \
  "UPDATE users SET role_id = (SELECT id FROM roles WHERE name = 'SYSTEM_ADMIN') WHERE email = 'email-cua-ban@example.com';"
```

Đăng xuất và đăng nhập lại để nhận token có vai trò `SYSTEM_ADMIN`.
