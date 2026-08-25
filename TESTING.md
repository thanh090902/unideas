# Hướng dẫn test / regression — Unideas Backend

Tài liệu này dùng để tự test lại toàn bộ API đã build (tính đến hết **Tuần 1**: Auth, Course catalog, S3 video, Enrollment, Cart, Order, Payment) sau mỗi lần thay đổi code. Đi kèm bộ Postman tại `postman/`.

## 1. Chuẩn bị môi trường

### 1.1. Bắt buộc (để chạy được app)

```bash
docker compose up -d          # Postgres + RabbitMQ
```

### 1.2. Tuỳ chọn — chỉ cần nếu muốn test thật S3 / Stripe

Không có 2 mục này, app vẫn chạy và toàn bộ API khác vẫn test được bình thường — chỉ riêng endpoint presign video (S3) và checkout (Stripe) sẽ trả lỗi rõ ràng (`8001 PAYMENT_PROVIDER_ERROR`, hoặc lỗi 500 cho S3) thay vì thành công. Đây **không phải bug**, là hành vi kỳ vọng khi chưa cấu hình.

```bash
export AWS_REGION=ap-southeast-1
export AWS_S3_BUCKET=<bucket-cua-ban>
export AWS_ACCESS_KEY_ID=<...>
export AWS_SECRET_ACCESS_KEY=<...>

export STRIPE_SECRET_KEY=sk_test_...
export STRIPE_WEBHOOK_SECRET=whsec_...
```

Lấy `STRIPE_WEBHOOK_SECRET` bằng Stripe CLI khi dev local:
```bash
stripe listen --forward-to localhost:8080/api/v1/payments/webhook/stripe
```
(in ra `whsec_...` — dùng giá trị đó, không dùng giá trị trong Dashboard vì khác nhau giữa CLI và Dashboard).

### 1.3. Reset DB sạch trước khi chạy regression (khuyến nghị)

Bộ Postman giả định DB sạch (giống CI) — nếu DB đã có `student1`/`instructor1`/category "Lap trinh" từ lần chạy trước, các bước "Register"/"Create Category" sẽ trả lỗi *đã tồn tại* (không phải bug, nhưng làm lệch luồng regression theo thứ tự).

```bash
docker compose down -v   # xoá volume Postgres - MẤT TOÀN BỘ DATA hiện có, cân nhắc trước khi chạy
docker compose up -d
```

### 1.4. Chạy app

```bash
./mvnw spring-boot:run
```
Chờ tới dòng `Started FinalProjectApplication`. Base URL: `http://localhost:8080/api/v1`. Swagger: `http://localhost:8080/api/v1/swagger-ui.html`.

## 2. Import bộ Postman

1. Mở Postman → **Import** → chọn cả 2 file:
   - `postman/Unideas.postman_collection.json`
   - `postman/Unideas.postman_environment.json`
2. Chọn environment **"Unideas Local"** ở góc trên phải Postman.
3. Collection đã tự khai báo biến (`studentToken`, `courseUuid`...) và có script tự động lưu token/id sau mỗi request thành công — **không cần copy tay** như lúc mới làm quen ở trên.

### Bước thủ công bắt buộc — gán role INSTRUCTOR/ADMIN

Dự án **chưa có `UserController`** (nằm ở phase sau) nên không có API gán role. Sau khi chạy hết 4 request `Register Student/Instructor/Second Instructor/Admin` trong folder **"01 - Auth"**, dừng lại và chạy SQL này trước khi tiếp tục chạy collection:

```bash
docker exec -i unideas-postgres psql -U unideas -d unideas -c \
  "UPDATE users SET role='INSTRUCTOR' WHERE username IN ('instructor1','instructor2'); UPDATE users SET role='ADMIN' WHERE username='admin1';"
```

`instructor2` chỉ dùng để test "sửa course không phải của mình" (`Update Course as Non-Owner`) — cần 1 instructor thật thứ hai vì admin không có quyền gọi endpoint đó ngay từ đầu (403 do role, chưa tới bước kiểm tra chủ sở hữu).

Request `"STOP: Promote instructor1/instructor2/admin1 role via SQL"` trong collection chỉ là placeholder nhắc việc — không tự làm được thay bạn.

## 3. Chạy regression

**Cách 1 — chạy từng request tay** theo đúng thứ tự folder (01 → 08), đọc tab **Test Results** sau mỗi request để xem pass/fail.

**Cách 2 — Collection Runner** (nhanh hơn, khuyến nghị khi đã quen):
1. Click phải vào collection **"Unideas API — Regression Suite"** → **Run collection**.
2. Đảm bảo đã chạy xong bước SQL promote role ở mục 2 trước khi bấm Run (Runner sẽ dừng giữa chừng ở đúng vị trí "STOP" nếu bạn để breakpoint — nhưng an toàn nhất là tự chạy 3 request Register + lệnh SQL trước, rồi mới Run cho phần còn lại từ "Login Student" trở đi).
3. Xem kết quả tổng ở cuối — tất cả phải **Pass**, trừ các request có tên bắt đầu bằng lỗi kỳ vọng (vd "expect 403", "expect 400") — các request đó **pass nghĩa là đúng trả về lỗi như mô tả trong tên**.

### Riêng phần S3 video — không tự động hoá được hoàn toàn trong Postman

Sau khi chạy request **"Presign Video Upload"** (folder 04):
1. Copy giá trị `result.s3PresignedPutUrl` trong response.
2. Tạo 1 request Postman mới thủ công: `PUT` tới URL đó, tab Body → **binary** → chọn 1 file bất kỳ, Send (không thêm header Authorization).
3. Quay lại chạy tiếp request **"Complete Video Upload"** trong collection.

Nếu bỏ qua bước 1-2, request "Complete Video Upload" vẫn trả 200 (backend không verify file đã lên S3 thật hay chưa ở bước này), nhưng `playbackUrl` ở bước sau sẽ trỏ tới 1 object không tồn tại trên S3 (mở link sẽ ra lỗi XML `NoSuchKey` từ AWS — không phải lỗi backend).

### Riêng phần Stripe webhook thật — cần Stripe CLI, không test được qua Postman đơn thuần

Request `"Checkout"` trong collection chỉ tạo `Order` + gọi Stripe tạo Checkout Session — nó **không** tự bắn webhook. Để test full luồng thanh toán thật:
```bash
stripe listen --forward-to localhost:8080/api/v1/payments/webhook/stripe
# terminal khac:
stripe trigger checkout.session.completed
```
hoặc mở `checkoutUrl` trả về từ request Checkout trên trình duyệt, thanh toán bằng thẻ test `4242 4242 4242 4242`, bất kỳ ngày hết hạn tương lai/CVC nào.

### Đã tự verify bộ Postman này bằng Newman (CLI runner)

Bộ collection đã được chạy thử tự động (`npx newman run`) trên 1 stack Postgres+RabbitMQ hoàn toàn cô lập (không đụng tới DB dev của bạn) để đảm bảo assertion đúng trước khi giao. Kết quả: **59/59 assertion pass** ở các folder 02, 03, 05, 07, 08; folder 04 và 06 (S3 video) fail đúng 4 assertion vì môi trường test đó không cấu hình AWS credentials — logic S3 presigned URL/playback đã được verify **thật** (không phải mock) ở phiên làm việc trước bằng chính S3 bucket của bạn (xem lịch sử: presign → PUT file → complete → list video có `playbackUrl` → mở được file).

## 4. Đối chiếu kết quả — cái gì là bug, cái gì là "chưa cấu hình"

| Hiện tượng | Là bug? | Ghi chú |
|---|---|---|
| `code:8001 PAYMENT_PROVIDER_ERROR` khi checkout | Không | Chưa set `STRIPE_SECRET_KEY` thật |
| HTTP 500 khi presign video | Không | Chưa set 4 biến AWS |
| `code:3001 Unauthenticated` dù đã có token | **Có thể là bug** | Kiểm tra token còn hạn (30 phút), không dính khoảng trắng/newline khi copy |
| `code:5002/6002/...` (already exists/in cart) ở request đầu tiên trong flow | Không | DB chưa reset sạch — xem mục 1.3 |
| Response thiếu field, sai kiểu dữ liệu, sai HTTP status so với bảng lỗi ở mục dưới | **Có** | Báo lại kèm response đầy đủ |

## 5. Bảng đối chiếu ErrorCode đã cài (để tự kiểm khi thấy lỗi lạ)

| Code | Ý nghĩa | HTTP |
|---|---|---|
| 2002/2003 | Email/Username đã tồn tại | 400 |
| 2004 | Sai mật khẩu | 400 |
| 3001 | Chưa đăng nhập / token sai | 401 |
| 3002 | Đã đăng nhập nhưng không đủ quyền | 403 |
| 5002 | Category trùng tên | 400 |
| 5003 | Course không tồn tại (hoặc chưa publish + không phải chủ) | 404 |
| 5004 | Không phải chủ course | 403 |
| 5005 | Course đã publish rồi | 400 |
| 5008 | Course không free, phải qua cart | 400 |
| 5009 | Đã ghi danh rồi | 400 |
| 5010 | Chưa ghi danh, không xem được video | 403 |
| 6001 | Giỏ hàng rỗng | 400 |
| 6002 | Course đã có trong giỏ | 400 |
| 6004 | Course free không được thêm vào giỏ | 400 |
| 7001 | Order không tồn tại | 404 |
| 7002 | Không phải chủ order | 403 |
| 8001 | Lỗi từ Stripe (thường do chưa cấu hình key thật) | 502 |
| 8002 | Chữ ký webhook không hợp lệ | 400 |

Bảng đầy đủ (bao gồm token/auth) xem `ErrorCode.java`.

## 6. Chạy test tự động (unit + context load)

```bash
./mvnw test
```
Hiện tại: **39 test**, cover toàn bộ business logic của Course/Enrollment/Cart/Order/Payment (Mockito, không cần DB) + 1 test load full Spring context thật với Postgres. CI (`.github/workflows/ci.yml`) chạy lại y hệt với Postgres + RabbitMQ container sạch trên mỗi PR vào `main`.
