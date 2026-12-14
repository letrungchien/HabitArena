# ADR-0001: Cấu trúc Monorepo và Kiến trúc Microservices cho HabitArena

- **Trạng thái:** Accepted
- **Ngày:** 2026-12-14

## Bối cảnh

HabitArena gồm một ứng dụng web (Next.js) và bốn thành phần backend độc lập (`api-gateway`, `auth-service`, `habit-service`, `challenge-service`) sử dụng chung hạ tầng MySQL 8, Redis 7 và Apache Kafka (KRaft).

## Quyết định

1. **Monorepo:** Tổ chức `frontend/`, `backend/`, `infrastructure/`, `docs/`, `scripts/` trong cùng một repository để đồng bộ hợp đồng API, cấu hình hạ tầng và quy trình CI.
2. **Độc lập từng Backend Service:** Mỗi thành phần trong `backend/` có `pom.xml`, `Dockerfile`, package root (`com.habitarena.<service>`) và `application.yml` riêng, kế thừa trực tiếp từ `spring-boot-starter-parent` thay vì dùng shared domain module, nhằm tránh rò rỉ logic giữa các service.
3. **Database-per-Service:** Tách 3 schema (`auth_db`, `habit_db`, `challenge_db`) với 3 tài khoản MySQL phân quyền riêng biệt. Không service nào được truy cập trực tiếp database của service khác.
4. **Cấu trúc phân tầng (Layered Architecture):** Mỗi business service tổ chức theo các package chuẩn (`config`, `controller`, `service`, `repository`, `entity`, `dto`, `mapper`, `exception`, `security`, `event`, `scheduler`). Riêng `api-gateway` là edge router reactive không sở hữu database nên chỉ giữ `config`, `exception`, `filter`, `security`.

