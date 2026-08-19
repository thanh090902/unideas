# Unideas — Backend

Nền tảng khoá học trực tuyến kiểu Udemy (đồ án tốt nghiệp). Spec đầy đủ (entity, API, roadmap) nằm trong tài liệu "Unideas Distinction Roadmap" — không nhân bản lại nội dung đó ở đây, README này chỉ nói cách chạy và cấu trúc code.

## Tech stack

Java 21 · Spring Boot 4.1 · Spring Security (JWT, Argon2) · Spring Data JPA + Flyway · PostgreSQL 16 · RabbitMQ · Stripe · springdoc-openapi.

## Chạy local

1. Cần Docker (cho Postgres + RabbitMQ) và JDK 21.
2. Khởi động hạ tầng:
   ```
   docker compose up -d
   ```
3. Chạy app (Flyway tự migrate schema khi start):
   ```
   ./mvnw spring-boot:run
   ```
4. API base URL: `http://localhost:8080/api/v1`
   Swagger UI: `http://localhost:8080/api/v1/swagger-ui.html`

Không cần set biến môi trường nào để chạy local — `application.properties` đã có default khớp với `docker-compose.yml`. Khi deploy thật, **bắt buộc** override tối thiểu: `APP_JWT_SECRET`, `DB_*`, `RABBITMQ_*` qua biến môi trường / AWS Secrets Manager — không commit secret thật vào repo.

## Test

```
./mvnw test
```

CI (`.github/workflows/ci.yml`) tự dựng Postgres + RabbitMQ làm service container và chạy lại y hệt lệnh trên cho mọi push/PR vào `main`.

## Cấu trúc package

Tổ chức theo domain, không theo layer thuần — chi tiết quy ước xem mục "Quy ước code" trong tài liệu đặc tả:

```
config/          Security, JWT, OpenAPI
controller/      REST controller — chỉ gọi service interface
dto/request/     Request DTO (record + validation annotation)
dto/response/    Response DTO (record)
entities/<domain>/
enums/
exception/       ErrorCode, AppException, GlobalExceptionHandler
mappers/         Entity <-> DTO, @Component riêng
repositories/<domain>/
service/interfaces/       Controller phụ thuộc interface, không phụ thuộc Impl
service/implementation/
```

## Migration

Flyway, versioned tại `src/main/resources/db/migration/`. Không dùng `ddl-auto=update` — mọi thay đổi schema phải đi qua file `V{n}__description.sql` mới.

| Version | Nội dung |
|---|---|
| V1 | `users`, `refresh_tokens` |

## Tiến độ

Đang ở **Tuần 1 / Ngày 1-2** của roadmap: auth JWT (register/login/refresh/logout/me), Argon2, exception handling, CI khung sườn. Xem tài liệu đặc tả để biết toàn bộ entity/API/roadmap còn lại.
