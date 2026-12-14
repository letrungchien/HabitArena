# Apache Kafka (KRaft Mode)

HabitArena sử dụng **Apache Kafka ở chế độ KRaft** (không dùng ZooKeeper) làm event backbone cho giao tiếp bất đồng bộ giữa các microservices (`auth-service`, `habit-service`, `challenge-service`).

## Cấu hình cục bộ

- Broker/Controller được định nghĩa trong `docker-compose.yml` (image `apache/kafka:3.9.0`).
- External listener (cho service chạy từ host): `localhost:9092`
- Internal listener (cho container trong mạng `habitarena-net`): `kafka:29092`

## Quy ước đặt tên topic dự kiến (chưa triển khai ở giai đoạn khởi tạo)

- `<domain>.<entity>.<event-name>` (ví dụ: `auth.user.registered`, `habit.checkin.completed`, `challenge.participant.joined`).

