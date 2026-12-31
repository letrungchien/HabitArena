# ADR-0002: Chỉ dùng 2 vai trò hệ thống, quyền chủ thử thách tính theo từng thử thách

- **Trạng thái:** Accepted
- **Ngày:** 2026-12-16
- **Thay thế:** mô hình 3 vai trò `MEMBER`, `CHALLENGE_HOST`, `SYSTEM_ADMIN` trong T002, T005, T006 bản đầu

## Bối cảnh

Thiết kế ban đầu có vai trò tài khoản `CHALLENGE_HOST`. `MEMBER` gọi API tạo thử thách bị trả `403 HOST_ROLE_REQUIRED`
và phải chờ quản trị viên nâng quyền. HabitArena là sản phẩm thực tế: người dùng muốn rủ bạn bè lập nhóm ngay,
không chấp nhận chờ admin duyệt. Các ứng dụng nhóm phổ biến (Strava, Duolingo…) đều để mọi người tự tạo nhóm.

## Quyết định

1. **Vai trò tài khoản (toàn hệ thống)** chỉ còn 2 giá trị:
   - `MEMBER`: mọi người dùng, được tạo thử thách.
   - `SYSTEM_ADMIN`: quản trị hệ thống, vẫn dùng được mọi tính năng của thành viên.
2. **Vai trò trong từng thử thách** (`challenge_participants.role_in_challenge`): người tạo là `HOST`,
   người tham gia bằng mã mời là `MEMBER`. Chỉ host của chính thử thách đó được sửa, hủy, đổi mã mời;
   người khác nhận `403 NOT_RESOURCE_OWNER`.
3. **Chống spam:** mỗi người tối đa **3** thử thách do mình làm host ở trạng thái `UPCOMING` hoặc `ACTIVE`.
   Tạo thử thách thứ 4 trả `409 ACTIVE_CHALLENGE_LIMIT_REACHED`.
4. Bỏ mã lỗi `HOST_ROLE_REQUIRED`. API `PATCH /admin/users/{userId}/role` vẫn giữ để đổi giữa `MEMBER` và `SYSTEM_ADMIN`.
5. Cơ sở dữ liệu: migration Flyway `V3__remove_challenge_host_role.sql` chuyển user đang có `CHALLENGE_HOST`
   về `MEMBER`, xóa dòng đó trong `roles` và thêm `CHECK (name IN ('MEMBER', 'SYSTEM_ADMIN'))`. Không sửa V1, V2.

## Hệ quả

- Đơn giản hơn cho người dùng và cho code: kiểm tra quyền thử thách là kiểm tra quyền sở hữu (`host_user_id = userId`),
  không cần `@PreAuthorize` theo vai trò cho nhóm API thử thách.
- JWT cũ có claim `role = CHALLENGE_HOST` (nếu còn) chỉ sống tối đa 15 phút; refresh token kế tiếp sẽ cấp `MEMBER`.
- Giới hạn 3 thử thách là con số khởi đầu, có thể đưa ra cấu hình sau nếu cần.
