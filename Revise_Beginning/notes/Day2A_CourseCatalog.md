# Day 2A — Course catalog, S3 video, free enrollment (commit `6c8a459` + `b8b6f0a` + `e44dfd6`)

> Note tinh gọn, chỉ ghi ý quan trọng nhất để ôn nhanh trước khi bảo vệ.

## 1. V2 migration — 5 bảng mới

| Bảng | Vai trò |
|---|---|
| `categories` | Lookup table đơn giản (id, name) |
| `courses` | Bảng trung tâm — khoá học |
| `course_videos` | Video bài giảng thuộc 1 khoá học |
| `enrollments` | Bảng nối N-N giữa `users` và `courses` (ai ghi danh khoá nào) |
| `video_progress` | Tiến độ xem từng video, trong phạm vi 1 lượt ghi danh |

**Quyết định thiết kế đáng nhớ:**
- `category_id` **nullable** (khoá học có thể chưa phân loại), `instructor_id` **NOT NULL** (bắt buộc có người dạy).
- **Không có bảng `instructors` riêng** — `users.role = INSTRUCTOR` quyết định, giữ nguyên tắc 1-bảng-user từ Day 1.
- `is_free` tách riêng khỏi so sánh `price = 0` — filter nhanh hơn, rõ nghĩa hơn.
- `completion_threshold_percent` (default 90) — field "ngủ", Day 2A chưa dùng, chờ tính năng certificate sau.
- **`enrollments.order_item_id` không có FK** (bảng `order_items` chưa tồn tại, sẽ tạo ở V3/Day 2B) — minh hoạ pattern Flyway: khai báo cột trước, thêm ràng buộc FK sau bằng migration mới, không sửa lại V2.
- `video_progress` trỏ qua `enrollment_id` (không trỏ thẳng `user_id`) — vì tiến độ gắn với **1 lượt ghi danh cụ thể**, không phải user nói chung.

## 2. Sơ đồ quan hệ đầy đủ (V1 + V2, 8 bảng)

```
categories ──1:N──> courses ──1:N──> course_videos
                        │                   │
users ──1:N──> refresh_tokens               │
  │                                         │
  ├──1:N (instructor_id)──> courses         │
  │                                         │
  └──N:N (qua enrollments)──> courses       │
            │                               │
            └──1:N──> video_progress <──N:1─┘
```

- `enrollments` = bảng nối N-N thật sự (`UNIQUE(user_id, course_id)` chặn ghi danh trùng).
- `video_progress` = bảng nối cấp 2, nối `enrollments` + `course_videos` (`UNIQUE(enrollment_id, video_id)`).
- `flyway_schema_history` — bảng riêng của Flyway, không thuộc domain app.

## 3. Câu hỏi hay gặp khi bảo vệ

- **Vì sao `enrollments` không trỏ thẳng user→course bằng FK đôi mà cần bảng riêng?** — Vì quan hệ N-N (1 user nhiều khoá, 1 khoá nhiều user) không thể biểu diễn bằng 1 FK đơn, phải dùng bảng nối.
- **`video_progress` sao không trỏ `user_id` cho gọn?** — Vì ý nghĩa là "tiến độ CỦA 1 LẦN ghi danh", tránh nhầm nếu sau này cho enroll lại khoá đã huỷ.
- **Flyway xử lý sao khi bảng A cần tham chiếu bảng B chưa tồn tại?** — Khai báo cột không FK trước (như `order_item_id`), thêm constraint ở migration sau khi bảng B đã có — không bao giờ sửa lại file migration cũ.

## 4. S3 presigned URL — ký như thế nào (SigV4)

`S3Presigner.presignPutObject(...)` **không gọi AWS** — tự tính chữ ký cục bộ bằng `AWS_SECRET_ACCESS_KEY` (HMAC-SHA256), nhét vào query string của URL. Không có round-trip mạng ở bước ký.

**4 bước SigV4:**
1. **Canonical request**: ghép method (`PUT`) + path (`/bucket/key`) + query string + header `host`/`x-amz-date` + payload hash (`UNSIGNED-PAYLOAD` — chưa biết nội dung file lúc ký).
2. **String-to-sign**: thuật toán + timestamp + credential scope (`ngày/region/s3/aws4_request`) + SHA-256 hash của canonical request.
3. **Signing key** — chuỗi HMAC lồng nhau: `dateKey = HMAC("AWS4"+secretKey, ngày)` → `regionKey = HMAC(dateKey, region)` → `serviceKey = HMAC(regionKey, "s3")` → `signingKey = HMAC(serviceKey, "aws4_request")`.
4. **Signature** = `HMAC(signingKey, stringToSign)` (hex) → gắn vào URL dưới dạng `X-Amz-Signature`, cùng `X-Amz-Credential`, `X-Amz-Date`, `X-Amz-Expires` (= `signatureDuration` trong code), `X-Amz-SignedHeaders`.

**Verify**: khi client PUT lên URL, S3 tự tính lại y hệt bằng secret key lưu phía AWS cho access key đó, so khớp chữ ký + kiểm tra chưa hết hạn (`X-Amz-Date` + `X-Amz-Expires`). Sai lệch path/method/query hoặc hết hạn → `403`.

→ Vì chữ ký tự mang theo quyền (đúng key, đúng method, đúng thời hạn), bucket vẫn giữ được "Block all public access" — client không cần AWS credentials, chỉ cần URL đã ký.

### 4.1 Secret key được lấy từ đâu — full flow từ lúc gọi API

1. **Lúc start app**: `source .env.local` chạy `export AWS_ACCESS_KEY_ID=...`/`export AWS_SECRET_ACCESS_KEY=...` trong shell cha → Maven fork tiến trình Java con → con tự thừa hưởng env của cha (cơ chế Unix `fork+exec`) → JVM đọc được 2 biến này qua `System.getenv(...)`.
2. **Lúc tạo bean `S3Presigner`** (`S3Config.java`): không gọi `.credentialsProvider(...)` → SDK tự gắn **`DefaultCredentialsProvider`** (chuỗi nguồn: system property → **env var** → `~/.aws/credentials` → IAM role trên EC2/ECS). Bước này mới chỉ cấu hình chuỗi tìm, **chưa đọc giá trị thật** (lazy).
3. **Lúc request tới** `POST /courses/{uuid}/videos/presign` → qua JWT filter → Controller → Service gọi `s3Presigner.presignPutObject(...)`.
4. **Ngay lúc đó** SDK mới gọi `credentialsProvider.resolveCredentials()` → đọc `AWS_ACCESS_KEY_ID`/`AWS_SECRET_ACCESS_KEY` từ env → giữ trong RAM (JVM), dùng làm key gốc cho chuỗi HMAC (`dateKey→regionKey→serviceKey→signingKey→signature`).
5. **Kết quả trả về** chỉ có Access Key ID (định danh, an toàn khi lộ) + chữ ký đã băm (hash 1 chiều, không suy ngược ra secret) — **secret key không bao giờ xuất hiện trong URL/response/log**.
