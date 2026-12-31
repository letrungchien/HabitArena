-- =============================================================================
-- V3 – Chuyển sang 2 vai trò hệ thống: MEMBER và SYSTEM_ADMIN.
-- Mọi MEMBER đều được tạo thử thách; người tạo là HOST của thử thách đó
-- (challenge_db.challenge_participants.role_in_challenge = 'HOST'), nên không
-- cần vai trò tài khoản CHALLENGE_HOST nữa.
-- Không sửa V1/V2 vì đã chạy trên các máy; làm theo thứ tự an toàn:
--   1. Chuyển user đang giữ CHALLENGE_HOST về MEMBER (không mất tài khoản nào).
--   2. Xóa dòng CHALLENGE_HOST trong roles.
--   3. Thêm CHECK để bảng roles chỉ còn nhận 2 giá trị hợp lệ.
-- =============================================================================

UPDATE users
SET role_id = (SELECT id FROM roles WHERE name = 'MEMBER')
WHERE role_id = (SELECT id FROM roles WHERE name = 'CHALLENGE_HOST');

DELETE FROM roles WHERE name = 'CHALLENGE_HOST';

UPDATE roles
SET description = 'Người dùng thông thường; được tạo thử thách và là host của thử thách mình tạo'
WHERE name = 'MEMBER';

ALTER TABLE roles
    MODIFY name VARCHAR(50) NOT NULL COMMENT 'MEMBER | SYSTEM_ADMIN',
    ADD CONSTRAINT ck_roles_name CHECK (name IN ('MEMBER', 'SYSTEM_ADMIN'));
