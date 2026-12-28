# Apache Kafka (KRaft Mode)

HabitArena sử dụng **Apache Kafka ở chế độ KRaft** (không dùng ZooKeeper) làm event backbone cho giao tiếp bất đồng bộ từ `habit-service` sang `challenge-service`.

## Cấu hình cục bộ

- Broker/Controller được định nghĩa trong `docker-compose.yml` (image `apache/kafka:3.9.0`).
- External listener (cho service chạy từ host): `localhost:9092`
- Internal listener (cho container trong mạng `habitarena-net`): `kafka:29092`

## Topic

Tên topic theo mẫu `<domain>.<entity>.<event>.v<phiên bản>`. habit-service tạo topic khi khởi động (`KafkaTopicConfig`), mỗi topic 3 partition, 1 bản sao. Key của message là `userId` nên event của một người luôn đúng thứ tự.

| Topic | Event | Consumer group (challenge-service) |
| --- | --- | --- |
| `habit.checkin.completed.v1` | `CheckInCompleted` | `challenge-xp` |
| `habit.streak.at_risk.v1` | `StreakAtRiskReminder` | `challenge-notification` |

Thêm trường mới vào payload thì giữ nguyên version. Đổi hoặc xoá trường thì tạo topic `.v2`.

Xem các topic đang có:

```bash
docker compose exec kafka /opt/kafka/bin/kafka-topics.sh --bootstrap-server localhost:29092 --describe
```
