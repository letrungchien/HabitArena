# Docker Infrastructure Notes

Thư mục này chứa tài liệu và cấu hình hỗ trợ cho Docker ở cấp toàn hệ thống.

- File compose trung tâm: `../../docker-compose.yml`
- Mỗi service trong `backend/` và `frontend/` sở hữu `Dockerfile` riêng để đảm bảo build độc lập và giữ build context gọn nhẹ.

## Profiles trong `docker-compose.yml`

- Mặc định (`docker compose up -d`): Chỉ khởi chạy tầng hạ tầng (MySQL 8, Redis 7, Kafka KRaft) để lập trình viên chạy các Spring Boot service và Next.js trực tiếp trên máy host khi phát triển.
- Toàn hệ thống (`docker compose --profile app up -d --build`): Khởi chạy cả hạ tầng và toàn bộ ứng dụng trong container.

