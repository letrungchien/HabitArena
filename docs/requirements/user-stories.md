# HabitArena – Phạm vi MVP, Use Case và User Story (T002)

> **Task:** T002 – Viết scope MVP, user story, use case và tiêu chí nghiệm thu
> **Phiên bản:** v1.0 · **Ngày:** 14/12/2026 · **Người thực hiện:** Lê Trung Chiến
> **Nguồn đối chiếu:** Tài liệu Đặc tả Dự án HabitArena (mục 1–3, 8), Hồ sơ Tổng hợp Dự án, file quản lý dự án v4 (T001–T077).
> **Tài liệu liên quan:** [ERD](../database/erd.md) · [API contract](../api/README.md) · [WebSocket & Kafka](../api/websocket-and-events.md)

---

## 1. Phạm vi MVP v1.0

### 1.1. Trong phạm vi (In-scope)

| Tính năng | Nội dung chính | Ưu tiên |
| --- | --- | --- |
| F01 – Phân tích yêu cầu & kiến trúc | Scope, user story, use case, kiến trúc, ERD, API contract, ADR, khung 3 service + Gateway | P0 |
| F02 – Tài khoản & phân quyền | Đăng ký/đăng nhập JWT, BCrypt, refresh token (rotation), vai trò MEMBER / CHALLENGE_HOST / SYSTEM_ADMIN | P0 |
| F03 – Hồ sơ người dùng | Xem/sửa hồ sơ, múi giờ IANA, bật/tắt nhắc nhở, giờ nhắc, mức riêng tư | P1 |
| F04 – Quản lý thói quen | CRUD habit, đơn vị, mục tiêu, lịch lặp, pause/resume/archive, bộ lọc | P0 |
| F05 – Theo dõi phiên hoạt động | State machine start/pause/resume/finish, chặn phiên xung đột, timeout | P0 |
| F06 – Check-in & tiến độ | Check-in theo ngày địa phương, chống trùng/đồng thời, streak, completion rate, lịch sử | P0 |
| F07 – Thử thách cộng đồng | Tạo/sửa challenge, mã mời, join/leave, danh sách thành viên, kiểm tra quyền Host | P0 |
| F08 – Gamification & Leaderboard | Outbox → Kafka, XP ledger idempotent, Redis Sorted Set, reconcile, Redis cache | P1 |
| F09 – Thông báo, realtime & nhắc giữ chuỗi | WebSocket STOMP, trung tâm thông báo, scheduler nhắc sắp mất chuỗi chống trùng | P1 |
| F10 – AI Habit Coach | Spring AI, dữ liệu tối thiểu, structured output, validate, người dùng xác nhận | P1 |
| F11 – Kiểm thử, triển khai & tài liệu | Unit/Integration/E2E, Docker Compose, README, OpenAPI, test report, deploy, demo | P0 |
| F12 – Giao diện Web App | Web App responsive Next.js + Tailwind cho toàn bộ hành trình khách hàng | P0 |

### 1.2. Ngoài phạm vi MVP (Giai đoạn 2)

- Mạng xã hội đầy đủ: kết bạn, nhắn tin 1–1, bảng tin, bình luận, thả cảm xúc.
- Ứng dụng di động gốc, push notification FCM/APNs, email marketing.
- Thanh toán gói trả phí, cửa hàng vật phẩm, huy hiệu đa tầng, Streak Freeze.
- Giám sát nâng cao (Prometheus/Grafana/ELK), Kubernetes, **rate limiting ở Gateway**.

---

## 2. Tác nhân (Actors)

| Tác nhân | Mã vai trò | Mô tả ngắn |
| --- | --- | --- |
| Khách | *(chưa đăng nhập)* | Người truy cập chưa có phiên đăng nhập; chỉ dùng được đăng ký/đăng nhập. |
| Thành viên | `MEMBER` | Quản lý hồ sơ, thói quen, phiên, check-in; tham gia thử thách bằng mã mời; xem bảng xếp hạng; nhận thông báo; dùng AI Coach. |
| Chủ thử thách | `CHALLENGE_HOST` | Có toàn bộ quyền của MEMBER, cộng thêm tạo/sửa/hủy thử thách do mình sở hữu, quản lý mã mời, theo dõi thành viên. |
| Quản trị viên | `SYSTEM_ADMIN` | Quản lý danh mục thói quen chuẩn, cấp vai trò cho người dùng, kích hoạt đối soát leaderboard, kiểm tra health check. |
| Hệ thống | *(tiến trình nền)* | Outbox Relay, Kafka Consumer cộng XP, Streak Reminder Scheduler, Session Timeout Job, Leaderboard Reconcile Job. |

> Mỗi tài khoản có **một** vai trò (`users.role_id`). Quyền được kế thừa theo thứ tự `MEMBER ⊂ CHALLENGE_HOST`; `SYSTEM_ADMIN` có thêm quyền quản trị và vẫn dùng được tính năng của thành viên.

---

## 3. Danh sách Use Case

| Mã | Tên use case | Tác nhân chính | Tính năng | Luồng nghiệp vụ |
| --- | --- | --- | --- | --- |
| UC-01 | Đăng ký tài khoản | Khách | F02 | BF-01 |
| UC-02 | Đăng nhập / Làm mới token / Đăng xuất | Khách, Thành viên | F02 | BF-01 |
| UC-03 | Cấp vai trò cho người dùng | Quản trị viên | F02 | BF-01 |
| UC-04 | Xem và cập nhật hồ sơ, múi giờ, nhắc nhở | Thành viên | F03 | BF-02 |
| UC-05 | Quản lý danh mục thói quen chuẩn | Quản trị viên | F04 | BF-03 |
| UC-06 | Tạo / sửa / xem thói quen kèm lịch lặp | Thành viên | F04 | BF-03 |
| UC-07 | Tạm dừng / tiếp tục / lưu trữ thói quen | Thành viên | F04 | BF-03 |
| UC-08 | Xem Dashboard "Hôm nay" | Thành viên | F04, F06, F12 | BF-03, BF-05 |
| UC-09 | Bấm giờ phiên hoạt động | Thành viên | F05 | BF-04 |
| UC-10 | Check-in hằng ngày | Thành viên | F06 | BF-05 |
| UC-11 | Xem lịch sử, streak và tỷ lệ hoàn thành | Thành viên | F06 | BF-05 |
| UC-12 | Tạo / sửa / hủy thử thách, quản lý mã mời | Chủ thử thách | F07 | BF-06 |
| UC-13 | Tham gia / rời thử thách bằng mã mời | Thành viên | F07 | BF-06 |
| UC-14 | Xem thành viên và tiến độ thử thách | Thành viên, Chủ thử thách | F07 | BF-06 |
| UC-15 | Cộng điểm XP khi check-in | Hệ thống | F08 | BF-07 |
| UC-16 | Xem bảng xếp hạng thử thách | Thành viên | F08 | BF-07 |
| UC-17 | Đối soát leaderboard Redis – MySQL | Quản trị viên, Hệ thống | F08 | BF-07 |
| UC-18 | Nhận cập nhật nhóm realtime | Thành viên | F09 | BF-08 |
| UC-19 | Nhắc sắp mất chuỗi cuối ngày | Hệ thống | F09 | BF-09 |
| UC-20 | Xem trung tâm thông báo, đánh dấu đã đọc | Thành viên | F09 | BF-09 |
| UC-21 | Yêu cầu AI Coach đề xuất mục tiêu 7 ngày | Thành viên | F10 | BF-10 |
| UC-22 | Xác nhận / từ chối đề xuất AI | Thành viên | F10 | BF-10 |

---

## 4. Quy ước viết User Story

- **Mã:** `US-<tính năng>.<số thứ tự>` (ví dụ `US-06.1`).
- **Mẫu câu:** *Là `<vai trò>`, tôi muốn `<hành động>` để `<lợi ích>`.*
- **Tiêu chí chấp nhận (AC):** câu khẳng định kiểm chứng được, ưu tiên ghi rõ mã HTTP và mã lỗi theo [chuẩn lỗi API](../api/README.md#3-chuẩn-mã-lỗi).
- **Truy vết:** mỗi story ghi luồng nghiệp vụ (BF), kịch bản kiểm thử (TC) và task (T) liên quan.
- **Definition of Done chung** (áp dụng cho mọi story chức năng):
  1. Code đã merge vào `develop` qua Pull Request và CI xanh.
  2. Có unit/integration test cho các AC liên quan đến backend.
  3. Endpoint khớp `docs/api/openapi.yaml`; lỗi trả theo chuẩn `ErrorResponse`.
  4. Màn hình có trạng thái loading / empty / error (nếu có UI).

---

## 5. User Story theo tính năng

### F02 – Tài khoản & phân quyền

#### US-02.1 · Đăng ký tài khoản
- **Vai trò:** Khách · **Ưu tiên:** P0 · **Truy vết:** BF-01, TC-01, T018, T021

> Là khách truy cập, tôi muốn đăng ký tài khoản bằng email và mật khẩu để bắt đầu xây dựng thói quen trên HabitArena.

**Tiêu chí chấp nhận**
1. Form yêu cầu email hợp lệ, mật khẩu 8–72 ký tự có cả chữ và số, tên hiển thị 2–100 ký tự.
2. Dữ liệu sai định dạng trả `400 VALIDATION_ERROR` kèm danh sách trường lỗi; UI hiển thị lỗi ngay dưới ô nhập.
3. Email đã tồn tại (không phân biệt hoa thường) trả `409 EMAIL_ALREADY_EXISTS`.
4. Mật khẩu được lưu dạng BCrypt (`password_hash`), không bao giờ lưu hay trả về mật khẩu rõ.
5. Tài khoản mới có vai trò `MEMBER`, `is_active = 1`, và một bản ghi `user_profiles` với múi giờ mặc định `Asia/Ho_Chi_Minh`, giờ nhắc 21.
6. Đăng ký thành công trả `201` kèm cặp access/refresh token để người dùng vào thẳng màn hình "Hôm nay".

#### US-02.2 · Đăng nhập
- **Vai trò:** Khách · **Ưu tiên:** P0 · **Truy vết:** BF-01, TC-01, T018, T021

> Là người dùng đã có tài khoản, tôi muốn đăng nhập bằng email và mật khẩu để truy cập dữ liệu của mình.

**Tiêu chí chấp nhận**
1. Đúng thông tin trả `200` gồm access token JWT (hạn 15 phút, chứa `sub = userId` và `role`) và refresh token (hạn 7 ngày).
2. Sai email hoặc mật khẩu trả `401 INVALID_CREDENTIALS` với cùng một thông báo (không tiết lộ email có tồn tại hay không).
3. Tài khoản bị khóa (`is_active = 0`) trả `403 ACCOUNT_DISABLED`.
4. Refresh token chỉ lưu dạng hash (`refresh_tokens.token_hash`).
5. Sau khi đăng nhập, UI điều hướng tới `/today`; truy cập route cần đăng nhập khi chưa có token sẽ chuyển về `/login`.

#### US-02.3 · Tự động làm mới phiên đăng nhập
- **Vai trò:** Thành viên · **Ưu tiên:** P0 · **Truy vết:** BF-01, TC-01, T018, T021

> Là người dùng đang thao tác, tôi muốn phiên đăng nhập được gia hạn tự động để không bị văng ra khi access token hết hạn.

**Tiêu chí chấp nhận**
1. Khi API trả `401 TOKEN_EXPIRED`, frontend tự gọi `POST /auth/refresh` một lần rồi gửi lại request gốc; người dùng không thấy gián đoạn.
2. Refresh thành công thu hồi token cũ (`revoked = 1`) và cấp cặp token mới (rotation).
3. Refresh token đã thu hồi, hết hạn hoặc không tồn tại trả `401 INVALID_REFRESH_TOKEN`; frontend xóa token và chuyển về `/login`.
4. Nhiều request cùng hết hạn đồng thời chỉ kích hoạt **một** lần refresh trên frontend.

#### US-02.4 · Đăng xuất
- **Vai trò:** Thành viên · **Ưu tiên:** P0 · **Truy vết:** BF-01, T018

> Là người dùng, tôi muốn đăng xuất để không ai khác dùng được phiên của tôi trên thiết bị này.

**Tiêu chí chấp nhận**
1. `POST /auth/logout` thu hồi refresh token được gửi lên và trả `204`.
2. Sau khi đăng xuất, dùng lại refresh token đó trả `401 INVALID_REFRESH_TOKEN`.
3. Frontend xóa token lưu cục bộ, ngắt WebSocket và chuyển về `/login`.

#### US-02.5 · Bảo vệ dữ liệu theo vai trò và quyền sở hữu
- **Vai trò:** Thành viên, Chủ thử thách, Quản trị viên · **Ưu tiên:** P0 · **Truy vết:** BF-01, TC-02, T019, T020

> Là người dùng, tôi muốn chỉ mình tôi xem và sửa được dữ liệu cá nhân, và mỗi vai trò chỉ làm được việc của vai trò đó.

**Tiêu chí chấp nhận**
1. Mọi endpoint ngoài `/auth/register`, `/auth/login`, `/auth/refresh` yêu cầu `Authorization: Bearer <accessToken>`; thiếu hoặc sai chữ ký trả `401 UNAUTHORIZED`, hết hạn trả `401 TOKEN_EXPIRED`.
2. Thao tác trên habit, session, check-in, đề xuất AI, thông báo của người khác trả `403 NOT_RESOURCE_OWNER`.
3. `MEMBER` gọi API tạo/sửa thử thách trả `403 HOST_ROLE_REQUIRED`; Host sửa thử thách không phải của mình trả `403 NOT_RESOURCE_OWNER`.
4. Người không phải `SYSTEM_ADMIN` gọi `/admin/**` trả `403 FORBIDDEN`.
5. Frontend ẩn các nút không đủ quyền (ví dụ "Tạo thử thách" với MEMBER), nhưng backend vẫn là nơi kiểm tra cuối cùng.

#### US-02.6 · Cấp vai trò Chủ thử thách
- **Vai trò:** Quản trị viên · **Ưu tiên:** P1 · **Truy vết:** BF-01, T019

> Là quản trị viên, tôi muốn đổi vai trò của một người dùng (ví dụ nâng MEMBER lên CHALLENGE_HOST) để họ có thể tạo thử thách cộng đồng.

**Tiêu chí chấp nhận**
1. Quản trị viên xem được danh sách người dùng (email, tên hiển thị, vai trò, trạng thái), có phân trang và tìm theo email.
2. Đổi vai trò sang một trong `MEMBER`, `CHALLENGE_HOST`, `SYSTEM_ADMIN`; giá trị khác trả `400 VALIDATION_ERROR`.
3. Quản trị viên không tự hạ vai trò của chính mình (`409 CANNOT_CHANGE_OWN_ROLE`).
4. Vai trò mới có hiệu lực từ access token kế tiếp (sau lần refresh gần nhất).

---

### F03 – Hồ sơ người dùng

#### US-03.1 · Xem và cập nhật hồ sơ
- **Vai trò:** Thành viên · **Ưu tiên:** P1 · **Truy vết:** BF-02, TC-03, T022, T025

> Là người dùng, tôi muốn xem và sửa tên hiển thị, ảnh đại diện và mức riêng tư để mọi người trong thử thách nhận ra tôi theo cách tôi muốn.

**Tiêu chí chấp nhận**
1. `GET /profile/me` trả email, vai trò, tên hiển thị, avatar, múi giờ, cài đặt nhắc, mức riêng tư.
2. `PUT /profile/me` chỉ sửa được hồ sơ của chính người đang đăng nhập; không có endpoint sửa hồ sơ người khác.
3. `privacyLevel` chỉ nhận `PUBLIC`, `FRIENDS`, `PRIVATE`; sai trả `400 VALIDATION_ERROR`.
4. Hồ sơ được cache trên Redis; sau khi cập nhật, lần đọc kế tiếp trả dữ liệu mới (cache bị vô hiệu hóa).
5. Khi Redis không hoạt động, API vẫn đọc từ MySQL và không trả `500`.

#### US-03.2 · Chọn múi giờ IANA
- **Vai trò:** Thành viên · **Ưu tiên:** P0 · **Truy vết:** BF-02, TC-03, TC-07, T023, T025

> Là người dùng, tôi muốn chọn múi giờ nơi tôi sống để ngày check-in, streak và giờ nhắc nhở tính đúng theo giờ địa phương của tôi.

**Tiêu chí chấp nhận**
1. Chỉ chấp nhận mã IANA hợp lệ (ví dụ `Asia/Ho_Chi_Minh`, `Asia/Tokyo`); giá trị khác (`GMT+7`, `abc`) trả `400 INVALID_TIMEZONE`.
2. UI gợi ý múi giờ của trình duyệt và cho tìm kiếm trong danh sách.
3. Sau khi đổi, mọi phép quy đổi `local_date` của check-in và khung giờ nhắc dùng múi giờ mới ngay từ request kế tiếp.

#### US-03.3 · Cài đặt nhắc giữ chuỗi
- **Vai trò:** Thành viên · **Ưu tiên:** P1 · **Truy vết:** BF-02, BF-09, TC-13, T023, T025

> Là người dùng, tôi muốn bật/tắt và chọn giờ nhận cảnh báo sắp mất chuỗi để được nhắc đúng lúc mình tiện.

**Tiêu chí chấp nhận**
1. `reminderEnabled` mặc định `true`, `reminderHour` mặc định `21`, nhận giá trị 0–23 theo giờ địa phương.
2. Tắt nhắc thì scheduler không tạo thông báo `STREAK_AT_RISK` cho người dùng này.
3. Giá trị giờ ngoài 0–23 trả `400 VALIDATION_ERROR`.

---

### F04 – Quản lý thói quen

#### US-04.1 · Tạo thói quen
- **Vai trò:** Thành viên · **Ưu tiên:** P0 · **Truy vết:** BF-03, TC-04, T026, T027, T030

> Là người dùng, tôi muốn tạo thói quen với tên, danh mục, đơn vị, mục tiêu mỗi ngày và lịch lặp để có kế hoạch rèn luyện rõ ràng.

**Tiêu chí chấp nhận**
1. Bắt buộc: `title` (1–150 ký tự), `categoryId` (danh mục đang hoạt động), `unit` (1–30 ký tự, ví dụ phút/trang/km), `targetValue > 0`, lịch lặp.
2. Lịch lặp gồm `frequencyType` (`DAILY`, `WEEKLY`, `CUSTOM`), `daysOfWeek` (ít nhất 1 ngày, lưu dạng bitmask 1–127), `startDate`, `endDate` tùy chọn và `endDate >= startDate`.
3. `targetValue <= 0`, lịch rỗng hoặc ngày sai trả `400 VALIDATION_ERROR`; danh mục không tồn tại/không hoạt động trả `400 CATEGORY_NOT_AVAILABLE`.
4. Thói quen mới có trạng thái `ACTIVE`, `currentStreak = bestStreak = 0`, trả `201`.
5. Habit và lịch lặp được lưu trong cùng một transaction.

#### US-04.2 · Xem danh sách và lọc thói quen
- **Vai trò:** Thành viên · **Ưu tiên:** P0 · **Truy vết:** BF-03, TC-04, T028, T030

> Là người dùng, tôi muốn xem danh sách thói quen của tôi và lọc theo trạng thái, danh mục để dễ quản lý.

**Tiêu chí chấp nhận**
1. Chỉ trả thói quen của người đang đăng nhập.
2. Lọc theo `status` (`ACTIVE`, `PAUSED`, `ARCHIVED`), `categoryId`; mặc định ẩn `ARCHIVED`.
3. Mỗi thói quen hiển thị tiêu đề, mục tiêu + đơn vị, lịch lặp, streak hiện tại, kỷ lục và trạng thái.
4. Danh sách rỗng hiển thị empty state "Chưa có thói quen nào – Tạo thói quen đầu tiên".

#### US-04.3 · Sửa thói quen
- **Vai trò:** Thành viên · **Ưu tiên:** P0 · **Truy vết:** BF-03, TC-02, TC-04, T027

> Là người dùng, tôi muốn sửa tên, mục tiêu, đơn vị hoặc lịch của thói quen khi kế hoạch thay đổi.

**Tiêu chí chấp nhận**
1. Áp dụng cùng quy tắc validation như khi tạo.
2. Sửa thói quen của người khác trả `403 NOT_RESOURCE_OWNER`; không tồn tại trả `404 RESOURCE_NOT_FOUND`.
3. Thói quen `ARCHIVED` không được sửa (`409 HABIT_ARCHIVED`).
4. Thay đổi mục tiêu không làm thay đổi các check-in đã ghi trong quá khứ.

#### US-04.4 · Tạm dừng, tiếp tục và lưu trữ thói quen
- **Vai trò:** Thành viên · **Ưu tiên:** P0 · **Truy vết:** BF-03, TC-04, T028, T030

> Là người dùng, tôi muốn tạm dừng, tiếp tục hoặc lưu trữ thói quen để danh sách hằng ngày chỉ có những việc tôi thực sự đang theo.

**Tiêu chí chấp nhận**
1. Chuyển trạng thái hợp lệ: `ACTIVE → PAUSED`, `PAUSED → ACTIVE`, `ACTIVE/PAUSED → ARCHIVED`. `ARCHIVED` là trạng thái cuối.
2. Chuyển sai luật trả `400 INVALID_STATE_TRANSITION`.
3. Thói quen `PAUSED`/`ARCHIVED` không xuất hiện trên "Hôm nay", không được start phiên hoặc check-in, và không bị scheduler nhắc.
4. Khi tạm dừng/lưu trữ, phiên đang `RUNNING`/`PAUSED` của thói quen đó chuyển `CANCELLED`.

#### US-04.5 · Xem Dashboard "Hôm nay"
- **Vai trò:** Thành viên · **Ưu tiên:** P0 · **Truy vết:** BF-03, BF-05, TC-04, T031

> Là người dùng, tôi muốn mở ứng dụng và thấy ngay các thói quen cần làm hôm nay cùng tiến độ để bắt tay vào việc.

**Tiêu chí chấp nhận**
1. Chỉ hiện thói quen `ACTIVE` có lịch rơi vào ngày hôm nay theo múi giờ của người dùng và nằm trong `[startDate, endDate]`.
2. Mỗi dòng cho biết đã check-in hôm nay hay chưa, streak hiện tại, có phiên đang chạy hay không.
3. Hiển thị tổng quan "Đã hoàn thành x/y" và cảnh báo khi còn thói quen có streak > 0 chưa check-in.
4. Giao diện dùng được trên màn hình 360px (mobile) và desktop.

#### US-04.6 · Quản lý danh mục thói quen chuẩn
- **Vai trò:** Quản trị viên · **Ưu tiên:** P1 · **Truy vết:** BF-03, TC-03, T026, T032

> Là quản trị viên, tôi muốn thêm, sửa, ẩn danh mục thói quen chuẩn để người dùng phân loại thói quen thống nhất.

**Tiêu chí chấp nhận**
1. Tên và slug danh mục là duy nhất; trùng trả `409 CATEGORY_ALREADY_EXISTS`.
2. Danh mục bị ẩn (`isActive = false`) không xuất hiện khi tạo thói quen mới nhưng thói quen cũ vẫn giữ danh mục đó.
3. Danh sách danh mục được cache Redis (TTL) và bị vô hiệu hóa ngay khi admin thay đổi.
4. Người dùng thường gọi `GET /categories` chỉ nhận danh mục đang hoạt động.

---

### F05 – Theo dõi phiên hoạt động

#### US-05.1 · Bắt đầu phiên bấm giờ
- **Vai trò:** Thành viên · **Ưu tiên:** P0 · **Truy vết:** BF-04, TC-06, T035, T036, T040

> Là người dùng, tôi muốn bấm Start để đo thời gian thực hiện thói quen.

**Tiêu chí chấp nhận**
1. Chỉ start được cho thói quen `ACTIVE` của chính mình (`409 HABIT_NOT_ACTIVE` nếu không).
2. Tạo phiên `RUNNING` với `startedAt`, `lastResumedAt` = thời điểm hiện tại (UTC) và `expiresAt` = `startedAt` + thời lượng tối đa (mặc định 4 giờ, cấu hình được).
3. Thói quen đã có phiên `RUNNING` hoặc `PAUSED` thì start lần nữa trả `409 SESSION_CONFLICT` kèm id phiên đang mở; ràng buộc được bảo vệ ở DB (`active_lock_key` UNIQUE), kể cả khi gửi đồng thời.

#### US-05.2 · Tạm dừng và tiếp tục phiên
- **Vai trò:** Thành viên · **Ưu tiên:** P0 · **Truy vết:** BF-04, TC-05, T036, T037, T040

> Là người dùng, tôi muốn tạm dừng khi bị gián đoạn và tiếp tục sau đó mà thời gian nghỉ không bị tính vào.

**Tiêu chí chấp nhận**
1. Pause chỉ hợp lệ khi `RUNNING`; Resume chỉ hợp lệ khi `PAUSED`. Sai luật trả `400 INVALID_STATE_TRANSITION`.
2. Pause cộng `now - lastResumedAt` vào `accumulatedSec`; Resume đặt lại `lastResumedAt = now`.
3. Có thể pause/resume nhiều lần; tổng thời lượng không bao gồm thời gian tạm dừng (ví dụ chạy 60s, nghỉ 30s, chạy 60s → ~120s).

#### US-05.3 · Khôi phục đồng hồ khi tải lại trang
- **Vai trò:** Thành viên · **Ưu tiên:** P0 · **Truy vết:** BF-04, TC-05, T036, T040

> Là người dùng, tôi muốn khi tải lại trang hoặc mở lại trình duyệt, đồng hồ vẫn hiển thị đúng thời gian đang chạy.

**Tiêu chí chấp nhận**
1. `GET /habits/{id}/sessions/active` trả phiên đang mở (nếu có) cùng `elapsedSec` do server tính và `serverTimeUtc`.
2. Không có phiên đang mở trả `204 No Content`.
3. Frontend dựng lại đồng hồ từ dữ liệu server (không dựa vào bộ đếm cục bộ).

#### US-05.4 · Hoàn thành phiên (và tự động check-in)
- **Vai trò:** Thành viên · **Ưu tiên:** P0 · **Truy vết:** BF-04, BF-05, TC-05, T036, T040

> Là người dùng, tôi muốn bấm Finish để chốt thời lượng thực và, nếu muốn, check-in luôn cho hôm nay.

**Tiêu chí chấp nhận**
1. Finish hợp lệ khi `RUNNING` hoặc `PAUSED` và chưa quá `expiresAt`; phiên chuyển `COMPLETED`, `endedAt = now`, thời lượng cuối = `accumulatedSec` (+ đoạn đang chạy nếu `RUNNING`).
2. Phiên đã quá hạn trả `409 SESSION_EXPIRED` và không ghi nhận thời lượng.
3. Nếu gửi `autoCheckIn = true`, hệ thống check-in hôm nay với `sessionId` của phiên; giá trị ghi nhận là `achievedValue` gửi lên, nếu bỏ trống thì bằng `targetValue` (frontend gợi ý số phút của phiên khi đơn vị là "phút").
4. Nếu hôm nay đã check-in, phiên vẫn `COMPLETED` và response báo `checkIn = null` kèm cảnh báo `CHECKIN_ALREADY_EXISTS` (không lỗi toàn bộ request).

#### US-05.5 · Hủy phiên và xử lý phiên quá hạn
- **Vai trò:** Thành viên, Hệ thống · **Ưu tiên:** P0 · **Truy vết:** BF-04, TC-06, T036, T037

> Là người dùng, tôi muốn hủy phiên bấm nhầm; và hệ thống tự đóng phiên bị bỏ quên để không chặn tôi mở phiên mới.

**Tiêu chí chấp nhận**
1. Cancel chuyển phiên `RUNNING`/`PAUSED` sang `CANCELLED`, không cộng thời lượng.
2. Job nền định kỳ chuyển phiên `RUNNING`/`PAUSED` có `expiresAt < now` sang `EXPIRED`; thời gian chưa xác nhận không được cộng.
3. Sau khi phiên bị `CANCELLED`/`EXPIRED`, người dùng start được phiên mới cho thói quen đó.

---

### F06 – Check-in & tiến độ

#### US-06.1 · Check-in một chạm
- **Vai trò:** Thành viên · **Ưu tiên:** P0 · **Truy vết:** BF-05, TC-07, TC-08, T038, T039, T043

> Là người dùng, tôi muốn bấm một lần để ghi nhận đã hoàn thành thói quen hôm nay.

**Tiêu chí chấp nhận**
1. Chỉ check-in thói quen `ACTIVE` của chính mình, có lịch hôm nay (`400 HABIT_NOT_DUE_TODAY` nếu không đến lịch).
2. `localDate` được tính từ thời điểm UTC của server theo múi giờ IANA của người dùng; client không được tự gửi ngày.
3. `achievedValue` tùy chọn (mặc định = `targetValue`), phải > 0; `isCompleted = achievedValue >= targetValue`.
4. Trả `201` cùng `currentStreak`, `bestStreak`, `completionRate7d` mới.
5. Ghi check-in, cập nhật streak và ghi sự kiện `CheckInCompleted` vào `outbox_events` trong **cùng một transaction**.

#### US-06.2 · Chống check-in trùng và đồng thời
- **Vai trò:** Thành viên · **Ưu tiên:** P0 · **Truy vết:** BF-05, TC-08, T039, T041

> Là người dùng, tôi muốn dù bấm nhiều lần hoặc mạng chập chờn, hệ thống chỉ ghi nhận đúng một lần mỗi ngày.

**Tiêu chí chấp nhận**
1. Ràng buộc `UNIQUE(habit_id, local_date)` đảm bảo tối đa một check-in mỗi thói quen mỗi ngày địa phương.
2. Gửi đồng thời 5 request: đúng 1 request nhận `201`, 4 request nhận `409 CHECKIN_ALREADY_EXISTS`; DB có đúng 1 check-in và 1 outbox event.
3. Nút Check-in trên UI bị khóa trong lúc gửi để tránh bấm đúp.

#### US-06.3 · Tính streak và tỷ lệ hoàn thành theo lịch
- **Vai trò:** Thành viên · **Ưu tiên:** P0 · **Truy vết:** BF-05, TC-07, T042, T043

> Là người dùng, tôi muốn thấy chuỗi ngày liên tiếp và tỷ lệ hoàn thành để biết mình đang tiến bộ thế nào.

**Tiêu chí chấp nhận**
1. Streak chỉ tính các **ngày đến lịch** có check-in `isCompleted = true`; ngày không có trong lịch không làm đứt chuỗi.
2. Bỏ lỡ một ngày đến lịch (đã qua hết ngày địa phương) thì streak về 0 ở lần tính kế tiếp.
3. Check-in lúc 23:55 và 00:05 (giờ Việt Nam) của hai ngày liên tiếp tạo hai `localDate` khác nhau và streak tăng lên 2.
4. `bestStreak` luôn ≥ `currentStreak`.
5. `completionRate` = số ngày đến lịch đã hoàn thành / số ngày đến lịch trong khoảng (7 ngày, 30 ngày).

#### US-06.4 · Xem lịch sử check-in và biểu đồ tiến độ
- **Vai trò:** Thành viên · **Ưu tiên:** P1 · **Truy vết:** BF-05, T039, T043

> Là người dùng, tôi muốn xem lịch sử check-in theo ngày và biểu đồ tiến độ của từng thói quen.

**Tiêu chí chấp nhận**
1. Lọc theo khoảng `from`–`to` (tối đa 366 ngày), sắp xếp ngày mới nhất trước, có phân trang.
2. Có endpoint tóm tắt trả streak hiện tại, kỷ lục, tỷ lệ hoàn thành 7/30 ngày và tổng giá trị đạt được.
3. Chỉ xem được lịch sử thói quen của chính mình.

---

### F07 – Thử thách cộng đồng

#### US-07.1 · Tạo thử thách
- **Vai trò:** Chủ thử thách · **Ưu tiên:** P0 · **Truy vết:** BF-06, TC-09, T053, T056

> Là chủ thử thách, tôi muốn tạo thử thách với tên, mô tả, quy tắc mục tiêu và thời hạn để rủ mọi người cùng rèn luyện.

**Tiêu chí chấp nhận**
1. Chỉ `CHALLENGE_HOST` (hoặc `SYSTEM_ADMIN`) tạo được; `MEMBER` nhận `403 HOST_ROLE_REQUIRED`.
2. Bắt buộc `title`, `targetRule`, `startDate`, `endDate`; `endDate >= startDate`, `startDate` không ở quá khứ.
3. Hệ thống sinh `inviteCode` duy nhất (ví dụ `READ30-XK9`); trạng thái `UPCOMING` nếu chưa đến ngày bắt đầu, ngược lại `ACTIVE`.
4. Host tự động là participant với `roleInChallenge = HOST`, có thể gắn một thói quen của mình (`linkedHabitId`).

#### US-07.2 · Sửa, hủy thử thách và đổi mã mời
- **Vai trò:** Chủ thử thách · **Ưu tiên:** P0 · **Truy vết:** BF-06, TC-02, T053, T054, T056

> Là chủ thử thách, tôi muốn sửa thông tin, hủy thử thách hoặc tạo mã mời mới khi mã cũ bị lộ.

**Tiêu chí chấp nhận**
1. Chỉ host sở hữu được sửa/hủy/đổi mã; người khác nhận `403 NOT_RESOURCE_OWNER`.
2. Không sửa được thử thách `COMPLETED`/`CANCELLED` (`409 CHALLENGE_CLOSED`).
3. Đổi mã mời làm mã cũ hết hiệu lực ngay lập tức.
4. Hủy thử thách chuyển trạng thái `CANCELLED`; leaderboard vẫn xem được nhưng không cộng XP mới.

#### US-07.3 · Tham gia thử thách bằng mã mời
- **Vai trò:** Thành viên · **Ưu tiên:** P0 · **Truy vết:** BF-06, TC-09, T054, T056

> Là thành viên, tôi muốn nhập mã mời để tham gia thử thách bạn bè chia sẻ và gắn một thói quen của tôi vào đó.

**Tiêu chí chấp nhận**
1. Mã mời không tồn tại trả `404 INVITE_CODE_NOT_FOUND`; thử thách đã kết thúc/hủy trả `409 CHALLENGE_CLOSED`.
2. Đã là thành viên `ACTIVE` trả `409 ALREADY_JOINED_CHALLENGE` (bảo vệ bởi `UNIQUE(challenge_id, user_id)`).
3. `linkedHabitId` bắt buộc, phải là thói quen `ACTIVE` của chính người dùng (challenge-service kiểm tra qua API nội bộ của habit-service); sai trả `400 INVALID_LINKED_HABIT`.
4. Người đã rời (`LEFT`) tham gia lại thì bản ghi cũ chuyển về `ACTIVE`, XP cũ được giữ.

#### US-07.4 · Rời thử thách
- **Vai trò:** Thành viên · **Ưu tiên:** P0 · **Truy vết:** BF-06, TC-09, T054

> Là thành viên, tôi muốn rời thử thách khi không muốn tiếp tục.

**Tiêu chí chấp nhận**
1. Chuyển participant sang `LEFT`, ghi `leftAt`; trả `204`.
2. Sau khi rời, check-in không còn cộng XP vào thử thách đó, người dùng biến mất khỏi leaderboard và mất quyền subscribe kênh realtime.
3. Host không được rời thử thách của mình (`409 HOST_CANNOT_LEAVE`); host muốn dừng thì hủy thử thách.

#### US-07.5 · Xem thử thách, thành viên và tiến độ
- **Vai trò:** Thành viên, Chủ thử thách · **Ưu tiên:** P0 · **Truy vết:** BF-06, T055, T056

> Là thành viên, tôi muốn xem danh sách thử thách của tôi, người tham gia và tiến độ của từng người.

**Tiêu chí chấp nhận**
1. Danh sách thử thách lọc được theo `hosted` (tôi tạo) hoặc `joined` (tôi tham gia).
2. Chi tiết và danh sách thành viên chỉ xem được bởi host hoặc participant `ACTIVE` (`403 NOT_CHALLENGE_MEMBER` nếu không).
3. Mỗi thành viên hiển thị tên hiển thị, vai trò, ngày tham gia, tổng XP, số ngày đã check-in trong thử thách.
4. Chỉ host mới thấy `inviteCode`.

---

### F08 – Gamification & Leaderboard

#### US-08.1 · Nhận XP khi check-in
- **Vai trò:** Hệ thống, Thành viên · **Ưu tiên:** P1 · **Truy vết:** BF-07, TC-10, T044, T045, T047, T048, T049

> Là thành viên của thử thách, tôi muốn mỗi lần check-in thói quen đã gắn với thử thách được cộng XP tự động.

**Tiêu chí chấp nhận**
1. Outbox Relay đọc `outbox_events` trạng thái `NEW`, publish lên topic `habit.checkin.completed.v1` (key = `userId`) rồi đánh dấu `PUBLISHED`; lỗi thì tăng `retry_count` và thử lại.
2. Consumer cộng XP cho mọi thử thách `ACTIVE` mà người dùng là participant `ACTIVE` với `linkedHabitId = habitId` và `localDate` nằm trong thời hạn thử thách.
3. Mỗi lần cộng ghi đúng một dòng `xp_ledger` với `deltaXp = baseXp + streakBonusXp`.
4. Gửi lặp cùng `eventId` hoặc consumer khởi động lại giữa chừng không cộng XP lần hai (bảo vệ bởi `processed_events` và `UNIQUE(event_id, challenge_id)`).
5. Ghi `processed_events`, `xp_ledger` và `notifications` trong cùng một transaction; cập nhật Redis và đẩy WebSocket sau khi commit.

#### US-08.2 · Xem bảng xếp hạng thử thách
- **Vai trò:** Thành viên · **Ưu tiên:** P1 · **Truy vết:** BF-07, TC-11, T050, T051, T061

> Là thành viên, tôi muốn xem thứ hạng của mọi người trong thử thách và vị trí của tôi.

**Tiêu chí chấp nhận**
1. Đọc từ Redis Sorted Set `leaderboard:challenge:{id}`; trả hạng, tên hiển thị, tổng XP, streak hiện tại, sắp giảm dần theo XP.
2. Luôn kèm dòng của người đang xem (`me`) kể cả khi ngoài top N.
3. Redis lỗi hoặc key không tồn tại thì tính từ `xp_ledger` (MySQL) và trả `source = MYSQL_FALLBACK`.
4. Chỉ host hoặc participant (kể cả đã `LEFT`) xem được; người ngoài nhận `403 NOT_CHALLENGE_MEMBER`.

#### US-08.3 · Đối soát leaderboard
- **Vai trò:** Quản trị viên, Hệ thống · **Ưu tiên:** P1 · **Truy vết:** BF-07, TC-11, T051, T052

> Là quản trị viên, tôi muốn đồng bộ lại bảng xếp hạng Redis từ sổ cái MySQL khi nghi ngờ lệch điểm.

**Tiêu chí chấp nhận**
1. `POST /admin/challenges/{id}/leaderboard/reconcile` tính lại tổng XP từ `xp_ledger` và ghi đè key Redis tương ứng.
2. Response cho biết số thành viên đã đồng bộ và số dòng bị lệch trước khi sửa.
3. Có job định kỳ (mặc định mỗi giờ) đối soát các thử thách `ACTIVE`.
4. Sau đối soát, Redis khớp 100% với tổng XP trong MySQL.

#### US-08.4 · Cache hồ sơ và danh mục
- **Vai trò:** Hệ thống · **Ưu tiên:** P1 · **Truy vết:** NFR-04, TC-03, T032, T033, T034

> Là hệ thống, tôi muốn cache hồ sơ và danh mục trên Redis có TTL để giảm tải MySQL mà vẫn đúng dữ liệu.

**Tiêu chí chấp nhận**
1. Lần đọc đầu là cache miss và ghi cache; lần đọc thứ hai là cache hit.
2. Mọi cập nhật xóa key tương ứng; lần đọc kế tiếp trả dữ liệu mới.
3. Redis gián đoạn thì đọc thẳng MySQL, không trả `500`.

---

### F09 – Thông báo, realtime & nhắc giữ chuỗi

#### US-09.1 · Xem hoạt động nhóm và thứ hạng thay đổi theo thời gian thực
- **Vai trò:** Thành viên · **Ưu tiên:** P1 · **Truy vết:** BF-08, TC-12, T057, T058, T059, T061

> Là thành viên, tôi muốn thấy ngay khi bạn trong nhóm check-in và bảng xếp hạng nhảy hạng mà không cần tải lại trang.

**Tiêu chí chấp nhận**
1. Client kết nối STOMP tại `/ws` với JWT trong header `CONNECT`; JWT sai/hết hạn bị từ chối kết nối.
2. Chỉ host hoặc participant `ACTIVE` subscribe được `/topic/challenges/{id}/leaderboard` và `/topic/challenges/{id}/activity`; người ngoài bị từ chối.
3. Sau khi một thành viên check-in, các trình duyệt đang mở nhận `LEADERBOARD_UPDATED` và `MEMBER_CHECKED_IN` trong vòng 2 giây.
4. Mất mạng: client tự kết nối lại theo backoff 2s → 4s → 8s → tối đa 30s, sau đó gọi REST để đồng bộ leaderboard và thông báo.
5. UI hiển thị trạng thái kết nối (Live / Đang kết nối lại).

#### US-09.2 · Nhận cảnh báo sắp mất chuỗi cuối ngày
- **Vai trò:** Hệ thống, Thành viên · **Ưu tiên:** P1 · **Truy vết:** BF-09, TC-13, T046, T058, T059, T060

> Là người dùng, tôi muốn được nhắc vào cuối ngày nếu còn thói quen có chuỗi mà chưa check-in để kịp giữ chuỗi.

**Tiêu chí chấp nhận**
1. Scheduler chạy mỗi 30 phút, chọn người dùng bật nhắc có giờ địa phương hiện tại == `reminderHour`.
2. Chỉ nhắc thói quen `ACTIVE`, đến lịch hôm nay, `currentStreak > 0` và chưa check-in hôm nay.
3. Mỗi thói quen chỉ có **tối đa một** cảnh báo mỗi ngày địa phương, bảo vệ bởi `UNIQUE(user_id, ref_id, local_date, notif_type)` với `ref_id = habit_id`, `notif_type = STREAK_AT_RISK`. Chạy scheduler hai lần không tạo bản ghi thứ hai.
4. Người dùng đang online nhận ngay qua `/user/queue/notifications`; offline thì đọc lại ở trung tâm thông báo.

#### US-09.3 · Trung tâm thông báo
- **Vai trò:** Thành viên · **Ưu tiên:** P1 · **Truy vết:** BF-09, TC-13, T058, T062

> Là người dùng, tôi muốn xem tất cả thông báo, biết có bao nhiêu thông báo chưa đọc và đánh dấu đã đọc.

**Tiêu chí chấp nhận**
1. Danh sách thông báo của chính mình, mới nhất trước, có phân trang và lọc `unreadOnly`.
2. Chuông hiển thị số chưa đọc (`GET /notifications/unread-count`).
3. Đánh dấu một hoặc tất cả là đã đọc; đánh dấu thông báo của người khác trả `404 RESOURCE_NOT_FOUND` (không tiết lộ sự tồn tại).
4. Thông báo `STREAK_AT_RISK` có nút đi thẳng tới check-in thói quen tương ứng.

---

### F10 – AI Habit Coach

#### US-10.1 · Nhận đề xuất mục tiêu 7 ngày từ AI
- **Vai trò:** Thành viên · **Ưu tiên:** P1 · **Truy vết:** BF-10, TC-14, T063, T064, T067

> Là người dùng, tôi muốn AI phân tích lịch sử 7 ngày của một thói quen và đề xuất mục tiêu vừa sức cho 7 ngày tới.

**Tiêu chí chấp nhận**
1. Chỉ gửi dữ liệu thống kê tối thiểu sang LLM (tỷ lệ hoàn thành, thời lượng trung bình, streak, mục tiêu, đơn vị, lịch); **không** gửi email, tên, id người dùng.
2. Kết quả được parse vào DTO có cấu trúc (`summaryText`, `suggestedTarget`, `suggestedDaysPerWeek`, `rationale`).
3. Backend kiểm tra giới hạn: `suggestedTarget` trong khoảng 50%–150% mục tiêu hiện tại và > 0; `suggestedDaysPerWeek` 1–7. Vi phạm trả `422 AI_RESPONSE_INVALID`, không lưu DB, ghi log.
4. Đề xuất hợp lệ được lưu `PENDING_CONFIRMATION` và trả `201`; chưa thay đổi thói quen.
5. LLM timeout (10s), lỗi mạng hoặc hết quota trả `503 AI_PROVIDER_UNAVAILABLE` với thông báo thân thiện; các tính năng khác không bị ảnh hưởng.
6. Thói quen chưa có đủ dữ liệu (ít hơn 3 ngày đến lịch trong 7 ngày qua) trả `400 INSUFFICIENT_HISTORY`.

#### US-10.2 · Xác nhận hoặc từ chối đề xuất
- **Vai trò:** Thành viên · **Ưu tiên:** P1 · **Truy vết:** BF-10, TC-14, T065, T067

> Là người dùng, tôi muốn tự quyết định có áp dụng đề xuất của AI hay không.

**Tiêu chí chấp nhận**
1. Xác nhận: trong một transaction, đề xuất chuyển `ACCEPTED`, ghi `confirmedAt`, cập nhật `targetValue` (và lịch nếu có đề xuất số ngày) của thói quen.
2. Từ chối: đề xuất chuyển `REJECTED`, thói quen giữ nguyên.
3. Chỉ xử lý được đề xuất `PENDING_CONFIRMATION` của chính mình; đề xuất đã xử lý trả `409 RECOMMENDATION_ALREADY_RESOLVED`.
4. Có thể xem lại lịch sử các đề xuất theo thói quen.

---

### F12 – Giao diện Web App

#### US-12.1 · Dùng tốt trên điện thoại và máy tính
- **Vai trò:** Thành viên · **Ưu tiên:** P0 · **Truy vết:** FR-12, T008, T068

> Là khách hàng, tôi muốn dùng HabitArena thoải mái trên cả điện thoại và máy tính.

**Tiêu chí chấp nhận**
1. Desktop dùng sidebar trái + topbar (trạng thái WS, chuông, avatar); màn hình < 768px dùng bottom tab 5 mục: Hôm nay, Thói quen, Thử thách, AI Coach, Hồ sơ.
2. Mọi màn hình có trạng thái loading (skeleton), empty state có nút hành động, và toast lỗi lấy từ `error.message`.
3. Nút gửi dữ liệu bị khóa trong khi đang gửi.
4. Không có lỗi CORS hay lỗi console trong hai luồng E2E chính.

> Các story giao diện cụ thể của từng màn hình (T021, T025, T030, T031, T040, T043, T056, T061, T062, T067) đã nằm trong AC của story tính năng tương ứng ở trên.

---

### F01 & F11 – Câu chuyện của chủ dự án

#### US-01.1 · Có tài liệu thiết kế trước khi code
- **Vai trò:** Chủ dự án · **Ưu tiên:** P0 · **Truy vết:** FR-01, T002, T003, T005, T006, T007

> Là chủ dự án, tôi muốn có scope, user story, ERD, API contract và ADR trước khi code để Backend và Frontend làm việc trên cùng một hợp đồng.

**Tiêu chí chấp nhận**
1. Tài liệu này, ERD (`docs/database/`) và API contract (`docs/api/`) nằm trong repo và hiển thị được trên GitHub.
2. `docs/api/openapi.yaml` hợp lệ theo OpenAPI 3 và mở được bằng Swagger UI.
3. Mọi bảng trong ERD khớp 16 bảng của tài liệu đặc tả.

#### US-11.1 · Chạy toàn hệ thống bằng một lệnh và có bằng chứng nghiệm thu
- **Vai trò:** Chủ dự án · **Ưu tiên:** P0 · **Truy vết:** FR-11, TC-15, TC-16, T069–T077

> Là chủ dự án, tôi muốn khởi chạy toàn bộ hệ thống bằng Docker Compose và có test report, video demo để bảo vệ.

**Tiêu chí chấp nhận**
1. `docker compose up -d --build` trên môi trường sạch đưa mọi container về trạng thái healthy.
2. Hai luồng E2E (cá nhân và nhóm) chạy thông suốt; 16 kịch bản TC-01…TC-16 có kết quả trong test report.
3. `scripts/backup.sh` và `scripts/restore.sh` sao lưu/khôi phục đủ 3 database.
4. Swagger UI được phục vụ từ OpenAPI của các service.

---

## 6. Ma trận truy vết

| Tính năng | User story | Kịch bản kiểm thử |
| --- | --- | --- |
| F02 | US-02.1 – US-02.6 | TC-01, TC-02 |
| F03 | US-03.1 – US-03.3 | TC-03 |
| F04 | US-04.1 – US-04.6 | TC-04 |
| F05 | US-05.1 – US-05.5 | TC-05, TC-06 |
| F06 | US-06.1 – US-06.4 | TC-07, TC-08 |
| F07 | US-07.1 – US-07.5 | TC-09 |
| F08 | US-08.1 – US-08.4 | TC-03, TC-10, TC-11 |
| F09 | US-09.1 – US-09.3 | TC-12, TC-13 |
| F10 | US-10.1 – US-10.2 | TC-14 |
| F11, F12 | US-11.1, US-12.1 | TC-15, TC-16 |

## 7. Tổng hợp theo vai trò

| Vai trò | User story |
| --- | --- |
| Khách | US-02.1, US-02.2 |
| Thành viên (MEMBER) | US-02.3 – US-02.5, US-03.x, US-04.1 – US-04.5, US-05.x, US-06.x, US-07.3 – US-07.5, US-08.2, US-09.1 – US-09.3, US-10.x, US-12.1 |
| Chủ thử thách (CHALLENGE_HOST) | Toàn bộ story của MEMBER + US-07.1, US-07.2 |
| Quản trị viên (SYSTEM_ADMIN) | US-02.6, US-04.6, US-08.3 |
| Hệ thống | US-05.5, US-08.1, US-08.3, US-08.4, US-09.2 |
| Chủ dự án | US-01.1, US-11.1 |
