# CLAUDE.md — Nguyên tắc code cho Unideas

> File này được Claude (Claude Code / Claude trong IntelliJ) tự động đọc mỗi khi bắt đầu làm việc trong repo này. Mục tiêu: giữ code mới nhất quán với code cũ, không phá vỡ logic đang chạy, và không phải nhắc lại quy ước mỗi lần prompt.
>
> Spec đầy đủ (entity, API, roadmap) nằm ở tài liệu "Unideas Distinction Roadmap" — file này **không lặp lại** nội dung đó, chỉ nói *cách* code, không nói *code gì*. Khi quy ước ở đây và spec mâu thuẫn, hỏi lại người dùng thay vì tự chọn.

## 0. Bối cảnh dự án

Unideas — nền tảng khoá học trực tuyến kiểu Udemy (đồ án tốt nghiệp).
Stack: Java 21 · Spring Boot 4.1 · Spring Security (JWT stateless, Argon2) · Spring Data JPA + Flyway · PostgreSQL 16 · RabbitMQ · Stripe · springdoc-openapi. Frontend (khi bắt đầu code) dự kiến theo phong cách ở `Sample/frontend`: Next.js App Router + TypeScript + Tailwind.

Trong repo có folder `Sample/` — đây là **project cũ, cùng tác giả**, dùng làm tài liệu tham khảo phong cách code (không phải code của Unideas, không sửa/deploy nó). Khi không chắc quy ước, so với `Sample/` trước khi tự bịa ra cách mới.

## 1. Nguyên tắc bao trùm — trước và sau khi implement

**Trước khi code:**
- Đọc code liên quan đã có trong repo trước (controller/service/entity cùng domain, hoặc phần tương ứng trong `Sample/`) — tái dùng pattern có sẵn, không tạo pattern mới cho việc đã có cách làm chuẩn.
- Với thay đổi chạm vào file/class đang tồn tại: liệt kê ngắn gọn những chỗ khác đang phụ thuộc vào nó (ai gọi service này, ai dùng entity này) trước khi sửa.
- Không tự ý đổi chữ ký (signature) của method public, route API, hoặc cấu trúc bảng đã có nếu không được yêu cầu rõ — nếu thấy cần đổi để làm tính năng mới, dừng lại hỏi thay vì tự quyết.
- Không tự ý thêm dependency mới vào `pom.xml` / `package.json` nếu có thể làm bằng thư viện đã có sẵn trong dự án.

**Sau khi code:**
- Chạy toàn bộ test hiện có trước khi báo hoàn thành: `./mvnw test`. Không được sửa/xoá/skip test cũ để "cho qua" — nếu test cũ fail vì thay đổi hợp lý, sửa lại test đó và giải thích tại sao.
- Tính năng mới có logic nghiệp vụ (service) bắt buộc có test đi kèm — unit test cho logic thuần, integration test (Testcontainers, đã có sẵn trong `pom.xml`) cho phần chạm DB thật.
- CI (`.github/workflows/ci.yml`) chạy lại toàn bộ test với Postgres + RabbitMQ thật trên mỗi push/PR vào `main` — coi CI xanh là điều kiện bắt buộc trước khi merge, không bypass.

## 2. Kiến trúc & cấu trúc package (backend)

```
config/          Security, JWT, OpenAPI
controller/      REST controller — chỉ gọi service qua interface, không có logic nghiệp vụ
dto/request/     Request DTO — record + validation annotation
dto/response/    Response DTO — record
entities/<domain>/
enums/
exception/       ErrorCode, AppException, GlobalExceptionHandler
mappers/         Entity <-> DTO, mỗi mapper là @Component riêng, method thủ công (không MapStruct)
repositories/<domain>/
service/interfaces/       Controller & class khác phụ thuộc interface này
service/implementation/   Không được phụ thuộc trực tiếp vào Impl từ bên ngoài
```

Entity và repository tách theo domain con (`entities/auth/`, `entities/organization/`...) — khi thêm domain mới, tạo subfolder mới theo mẫu này, không dồn hết vào một folder phẳng.

## 3. Response & lỗi — bắt buộc theo đúng format hiện có

Mọi endpoint trả về `ApiResponse<T>` (builder), không trả entity/DTO trần:

```java
return ApiResponse.<XxxResponse>builder()
        .result(service.doThing(request))
        .message("Mô tả ngắn hành động vừa thành công")
        .path(http.getRequestURI())
        .timestamp(System.currentTimeMillis())
        .build();
```

Lỗi: luôn `throw new AppException(ErrorCode.XXX)`, không throw `RuntimeException` trần hay tự trả `ResponseEntity` lỗi trong controller/service — `GlobalExceptionHandler` xử lý tập trung.

Thêm `ErrorCode` mới phải đặt đúng dải số theo domain đã quy ước và không trùng code đã dùng:
`1000` validation · `2000` user · `3000` auth · `4000` token · `5000` course · `6000` cart · `7000` order · `8000` payment · `9000` certificate · `10000` urgency.

Giữ đúng phân biệt: **401 (UNAUTHENTICATED)** = chưa đăng nhập/token sai, **403 (FORBIDDEN)** = đã đăng nhập nhưng không đủ quyền — không gộp chung hai trường hợp này.

## 4. Quy ước code khác

- Lombok: `@FieldDefaults(level = AccessLevel.PRIVATE)` + `@RequiredArgsConstructor` để constructor injection — không dùng field injection (`@Autowired` trên field).
- Bảo mật: JWT stateless (không session, không `UserDetailsServiceAutoConfiguration`), mã hoá mật khẩu bằng Argon2 (`Argon2PasswordEncoder`).
- Schema DB: **chỉ qua Flyway**, file mới `V{n}__mo_ta.sql` trong `src/main/resources/db/migration/`. Tuyệt đối không dùng `ddl-auto=update`, không sửa lại migration cũ đã áp dụng — sửa sai thì viết migration mới để fix.
- Secret: không commit secret thật. Mọi secret đọc qua biến môi trường, có default an toàn cho dev trong `application.properties`. Khi lên production dùng AWS Secrets Manager (xem README).
- Comment: viết tiếng Việt, chỉ giải thích **tại sao** khi quyết định không hiển nhiên (ví dụ: tại sao loại một auto-config, tại sao chọn 401 thay vì 403 mặc định). Không comment diễn giải lại điều code đã nói rõ.
- Controller đặt banner comment `// ================= TÊN HÀNH ĐỘNG =================` phía trên mỗi endpoint, giữ nguyên style này khi thêm endpoint mới.

## 5. Frontend (khi bắt đầu code, theo phong cách `Sample/frontend`)

- Next.js App Router + TypeScript (`strict: true`), Tailwind v4 utility-first — không viết file CSS riêng cho từng component.
- Component UI dùng lại từ `components/ui/` (shadcn/ui) thay vì tự viết lại từ đầu.
- Context provider riêng cho từng mối quan tâm (Auth, Language/i18n, Theme) — theo mẫu `AuthProvider.tsx`, `LanguageProvider.tsx`.
- Chỉ đánh dấu `"use client"` cho component thực sự cần state/hook/browser API; ưu tiên server component khi có thể.
- Icon dùng `lucide-react`, gọi API qua `axios`, thông báo dùng `react-hot-toast` — giữ nhất quán, không trộn thêm thư viện tương đương khác.

## 6. Khi không chắc

Nếu một yêu cầu mơ hồ, hoặc việc implement đòi hỏi đổi schema đã có / đổi hợp đồng API đã có / đổi luồng auth / đổi luồng thanh toán — dừng lại và hỏi rõ trước khi code, thay vì đoán và implement.
