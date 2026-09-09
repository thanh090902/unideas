# Hướng dẫn test / regression — Unideas

Tài liệu này dùng để tự test lại toàn bộ hệ thống đã build (tính đến hết **Tuần 1**: Auth, Course catalog, S3 video, Enrollment, Cart, Order, Payment, User management) sau mỗi lần thay đổi code. Có 2 cách:

- **Mục 0 — test qua giao diện thật** (khuyến nghị, giờ đã có frontend): dùng trình duyệt, không cần Postman, không cần SQL tay.
- **Mục 1-6 — test qua Postman/API trực tiếp**: dùng khi cần kiểm tra API độc lập với UI, hoặc debug sâu.

## 0. Test full flow qua giao diện (UI) — step by step

### 0.1. Khởi động cả 2 server

```bash
docker compose up -d              # Postgres + RabbitMQ (nếu chưa chạy)
./mvnw spring-boot:run             # backend, cổng 8080
```
Terminal khác:
```bash
cd frontend
npm run dev                        # frontend, cổng 3000
```
Mở trình duyệt: `http://localhost:3000`.

> Muốn test S3 video / Stripe checkout thật thì set biến môi trường trước khi chạy backend — xem mục 1.2 bên dưới. Không set thì 2 phần đó vẫn thất bại có kiểm soát (lỗi rõ ràng), không crash app.

### 0.2. Tạo tài khoản Admin đầu tiên

`POST /users` (tạo Instructor/Admin) yêu cầu đã đăng nhập bằng ADMIN — nhưng chưa có ADMIN nào thì không đăng nhập được, đây là **bài toán con gà quả trứng chỉ xảy ra đúng 1 lần** trên một DB mới. Cách xử lý (chỉ cần làm 1 lần cho mỗi DB mới):

```bash
# 1. Đăng ký 1 tài khoản STUDENT bình thường qua UI (/register), ví dụ username "admin1"
# 2. Rồi promote đúng 1 tài khoản đó lên ADMIN bằng SQL (chỉ lần này thôi):
docker exec -i unideas-postgres psql -U unideas -d unideas -c \
  "UPDATE users SET role='ADMIN' WHERE username='admin1';"
```
Từ đây trở đi, **không cần SQL nữa** — mọi Instructor/Admin khác được tạo qua giao diện `/admin/users` (đăng nhập bằng admin1 ở bước trên).

### 0.3. Luồng Student — đăng ký, mua khoá học, học

1. Vào `/register` → đăng ký tài khoản STUDENT mới (ví dụ `student1`).
2. Ở trang chủ `/`: thử ô tìm kiếm, chọn 1 category, tick **"Show free courses only"** — danh sách phải lọc đúng.
3. Bấm vào 1 khoá **free** → trang chi tiết → **Enroll** → phải chuyển được vào `/my-learning` và thấy khoá vừa học.
4. Bấm vào 1 khoá **có phí** → **Add to cart** → vào `/cart` → **Checkout**.
   - Nếu chưa cấu hình Stripe thật: sẽ thấy lỗi rõ ràng (không crash) — đúng hành vi kỳ vọng, xem mục 4.
   - Nếu đã cấu hình Stripe test key: sẽ chuyển sang trang Stripe Checkout thật, thanh toán bằng thẻ test `4242 4242 4242 4242`, ngày hết hạn tương lai bất kỳ, CVC bất kỳ → quay lại `/checkout/success`.
5. Vào `/orders` → thấy order vừa tạo, bấm vào xem chi tiết `/orders/[id]`.
6. Vào `/my-learning` → bấm vào khoá đã enroll → `/learn/[uuid]` → video phải phát được (cần khoá đã có video thật từ S3, xem mục 0.4) và tiến độ phải được ghi nhận (kiểm tra lại sau khi tua/xem một đoạn rồi rời trang, quay lại xem % tiến độ có tăng không).

### 0.4. Luồng Instructor — tạo và publish khoá học

1. Đăng nhập admin1 → `/admin/users` → tạo tài khoản role **Instructor** (VD `instructor1`, nhớ password tạm).
2. Đăng xuất, đăng nhập lại bằng `instructor1`.
3. Vào `/instructor` → **Create course** → điền form, chọn radio **Free** hoặc **Paid** (Paid sẽ hiện thêm ô giá).
4. Vào trang sửa khoá vừa tạo → upload video (cần đã set 4 biến `AWS_*` thật ở backend — không set thì bước PUT lên S3 sẽ lỗi rõ ràng, không crash).
5. Bấm **Publish** → quay lại `/instructor` xác nhận trạng thái đổi thành Published.
6. (Tuỳ chọn) Tạo thêm `instructor2` qua `/admin/users`, thử sửa course của `instructor1` bằng token của `instructor2` — phải bị từ chối (403) để xác nhận kiểm tra quyền sở hữu hoạt động đúng.

### 0.5. Luồng Admin — quản trị

1. `/admin/categories` — tạo category mới, xác nhận hiện trong danh sách và trong dropdown khi Instructor tạo course.
2. `/admin/orders` — lọc theo status (PENDING/PAID/FAILED/CANCELLED/REFUNDED), xác nhận order Student vừa tạo ở 0.3 xuất hiện đúng status.
3. `/admin/users` — lọc theo role, xác nhận `student1`/`instructor1`/`admin1` đều hiện đúng.

Hoàn thành hết 0.3-0.5 nghĩa là đã đi qua toàn bộ luồng chính của cả 3 role bằng giao diện thật, không cần Postman.

## 1. Chuẩn bị môi trường (test qua Postman/API — tuỳ chọn, xem thêm mục 0)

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

### Gán role INSTRUCTOR/ADMIN — giờ có `UserController`, chỉ cần SQL đúng 1 lần

`UserController` đã có (`POST /users`, cần token ADMIN) nên **không cần SQL để tạo thêm Instructor/Admin nữa** — xem mục 0.2 để tạo ADMIN đầu tiên (chỉ cần làm 1 lần cho mỗi DB mới), sau đó dùng chính request `Create User` (folder "01 - Auth" hoặc "09 - Users" tuỳ phiên bản collection) với token admin để tạo `instructor1`, `instructor2`, `admin2`...

`instructor2` chỉ dùng để test "sửa course không phải của mình" (`Update Course as Non-Owner`) — cần 1 instructor thật thứ hai vì admin không có quyền gọi endpoint đó ngay từ đầu (403 do role, chưa tới bước kiểm tra chủ sở hữu).

Request `"STOP: Promote instructor1/instructor2/admin1 role via SQL"` trong collection là artefact từ trước khi có `UserController` — có thể bỏ qua/xoá khi cập nhật lại bộ Postman; hành vi đúng hiện tại là dùng `POST /users`.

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
Hiện tại: **45 test**, cover toàn bộ business logic của User/Course/Enrollment/Cart/Order/Payment (Mockito, không cần DB) + 1 test load full Spring context thật với Postgres. CI (`.github/workflows/ci.yml`) chạy lại y hệt với Postgres + RabbitMQ container sạch trên mỗi PR vào `main` — **lưu ý: repo chưa từng push lên GitHub remote nên CI này chưa thật sự chạy lần nào, chỉ mới verify được `./mvnw test` local.**
