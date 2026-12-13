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
3. Chạy app — **bắt buộc** set `DB_PORT=5434` và `RABBITMQ_PORT=5673` (cổng đã đổi trong `docker-compose.yml` của riêng project này để không đụng Postgres/RabbitMQ 5432/5672 mặc định của project chính; `application.properties` vẫn giữ default 5432/5672 để khớp production):
   ```
   DB_PORT=5434 RABBITMQ_PORT=5673 ./mvnw spring-boot:run
   ```
4. API base URL: `http://localhost:8080/api/v1`
   Swagger UI: `http://localhost:8080/api/v1/swagger-ui.html`

Khi deploy thật, **bắt buộc** override tối thiểu: `APP_JWT_SECRET`, `DB_*`, `RABBITMQ_*` qua biến môi trường / AWS Secrets Manager — không commit secret thật vào repo.

## Test

```
DB_PORT=5434 RABBITMQ_PORT=5673 ./mvnw test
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
| V2 | `categories`, `courses`, `course_videos`, `enrollments`, `video_progress` |

## Tiến độ

Đang ở **Tuần 1 / Ngày 5-6** của roadmap: auth JWT xong, thêm course catalog (CRUD/publish), upload video qua S3 presigned URL, ghi danh khoá free. Còn lại của Tuần 1: Cart/Order/Payment (Stripe) + RabbitMQ listener (Ngày 7-8). Xem tài liệu đặc tả để biết toàn bộ entity/API/roadmap còn lại.

Endpoint mới cần biến môi trường AWS để hoạt động thật (app vẫn start bình thường không có chúng, chỉ presign S3 sẽ lỗi lúc gọi):
`AWS_REGION`, `AWS_S3_BUCKET`, `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY` (2 biến sau là chuẩn AWS SDK, không khai trong `application.properties`).
