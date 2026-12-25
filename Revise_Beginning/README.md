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
3. Chạy app — bắt buộc set `DB_PORT=5434` và `RABBITMQ_PORT=5673` (tránh đụng port với Postgres/RabbitMQ của project chính, Flyway tự migrate schema khi start):
   ```
   DB_PORT=5434 RABBITMQ_PORT=5673 ./mvnw spring-boot:run
   ```
4. API base URL: `http://localhost:8080/api/v1`
   Swagger UI: `http://localhost:8080/api/v1/swagger-ui.html`

Không cần set biến môi trường nào để chạy local — `application.properties` đã có default khớp với `docker-compose.yml`. Khi deploy thật, **bắt buộc** override tối thiểu: `APP_JWT_SECRET`, `DB_*`, `RABBITMQ_*` qua biến môi trường / AWS Secrets Manager — không commit secret thật vào repo.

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
| V3 | `carts`, `cart_items`, `orders`, `order_items`, `payments` (+ FK `enrollments.order_item_id`) |

## Tiến độ

**Tuần 1 xong** (Ngày 1-8): auth JWT/RBAC, course catalog (CRUD/publish/search), upload video qua S3 presigned URL, ghi danh khoá free, giỏ hàng, checkout Stripe (Checkout Session + webhook), RabbitMQ `OrderPaidListener` tự ghi danh khi thanh toán thành công. Còn lại: Tuần 2 (Web3/NFT), Tuần 3 (thảo luận + AI + urgency), Tuần 4 (test/CI-CD/buffer). Xem tài liệu đặc tả để biết toàn bộ entity/API/roadmap còn lại.

Endpoint mới cần biến môi trường ngoài để hoạt động thật (app vẫn start bình thường không có chúng, chỉ endpoint liên quan sẽ lỗi lúc gọi):
- S3: `AWS_REGION`, `AWS_S3_BUCKET`, `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY` (2 biến sau là chuẩn AWS SDK, không khai trong `application.properties`)
- Stripe: `STRIPE_SECRET_KEY`, `STRIPE_WEBHOOK_SECRET`, `STRIPE_SUCCESS_URL`, `STRIPE_CANCEL_URL`

Biết trước (chưa làm, không phải bug): `OrderFailedListener` mới log, chưa gửi email thật (chờ dựng template email — stretch); giỏ hàng/đơn hàng giả định 1 loại tiền tệ (USD) cho MVP.
