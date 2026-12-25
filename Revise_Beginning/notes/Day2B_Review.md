# Day 2B — Cart, Order, Stripe, Webhook, RabbitMQ (ôn chi tiết)

> Commit gốc: `8eaf465` (cart, order, Stripe webhook) + `9798ad8` (fix webhook bỏ sót event).
> Migration: `V3__cart_order_payment.sql`. Package: `src/main/java/com/ThanhT/Final_project/`.
> Bản tóm tắt ngắn: `Day2B_Cart_Order_Stripe.md`. File này là bản ôn chi tiết theo từng flow, có ví dụ và DB trước/sau.

## Mục lục
1. [Bức tranh tổng — 5 chặng mua khoá](#1-bức-tranh-tổng--5-chặng-mua-khoá)
2. [Giỏ hàng (Flow 1–3)](#2-giỏ-hàng-flow-13)
3. [Checkout + trang Stripe (Flow 4)](#3-checkout--trang-stripe-flow-4)
4. [Webhook + RabbitMQ (Flow 5)](#4-webhook--rabbitmq-flow-5)
5. [Hai secret của Stripe — không nhầm với S3](#5-hai-secret-của-stripe--không-nhầm-với-s3)
6. [DB qua từng bước](#6-db-qua-từng-bước)
7. [Xem đơn hàng (Flow 6–9)](#7-xem-đơn-hàng-flow-69)
8. [Config](#8-config)
9. [Điểm yếu / hướng cải tiến](#9-điểm-yếu--hướng-cải-tiến)
10. [Câu trả lời ngắn khi bảo vệ](#10-câu-trả-lời-ngắn-khi-bảo-vệ)

---

## 1. Bức tranh tổng — 5 chặng mua khoá

Ví dụ: Lan mua "Spring Boot nâng cao" $29.99.

| Chặng | Lan làm gì | Request | Ai nói với ai |
|---|---|---|---|
| 1 | Bấm **Add to cart** ở trang chi tiết | `POST /cart/items` | FE → BE |
| 2 | Xem / xoá trong **giỏ** `/cart` | `GET /cart`, `DELETE /cart/items/{uuid}` | FE → BE |
| 3 | Bấm **Checkout** | `POST /orders/checkout` | FE → BE → **Stripe API** |
| 4 | Nhập thẻ trên **trang Stripe**, bấm Pay | — | Lan ↔ **Stripe** (Unideas không biết gì) |
| 5 | (tự động) Stripe báo đã trả tiền | `POST /payments/webhook/stripe` | **Stripe → BE** → RabbitMQ → listener |

Kết quả cuối giống ghi danh free ở Day 2A: 1 dòng `enrollments`, khác ở chỗ có `order_item` trỏ về đơn đã trả.

**5 bảng mới (V3):** `carts` (1 user 1 giỏ) · `cart_items` · `orders` (PENDING → PAID / FAILED) · `order_items` · `payments`. V3 cũng thêm FK `enrollments.order_item_id → order_items.id`.

---

## 2. Giỏ hàng (Flow 1–3)

📂 `controller/CartController.java` (`@RequestMapping("/cart")`, mọi endpoint `@PreAuthorize` STUDENT) · `service/implementation/CartServiceImpl.java` · `entities/cart/*` · `mappers/CartMapper.java`

### Flow 1 — Thêm vào giỏ `POST /cart/items` `{ "courseId": "<uuid>" }`
- **Màn hình:** trang chi tiết khoá trả phí, nút **Add to cart**. FE: chưa đăng nhập → sang `/login`; xong → `refreshCart()` (CartProvider) → số trên icon giỏ ở Navbar tăng.
- **Phần 1 — khoá có được bỏ giỏ không:** tồn tại · PUBLISHED (không → 404/5003) · không free (free → 400/6004) · chưa sở hữu (`existsByUserIdAndCourseId` → 400/6003, chặn trả tiền 2 lần).
- **Phần 2 — lấy giỏ, chưa có thì tạo** ("lazy", chỉ INSERT khi thêm món đầu). 1 user 1 giỏ: `@OneToOne` + `user_id UNIQUE`.
- **Phần 3 — bỏ vào giỏ:** đã có → 400/6002; tạo `CartItemEntity` với **`unitPriceSnapshot = course.price`** (chụp giá: giảng viên đổi giá sau thì giỏ vẫn giữ giá cũ).
- Trả **cả giỏ** (`CartResponse(items, totalAmount, currency)`).

### Flow 2 — Xem giỏ `GET /cart`
- **Màn hình:** `/cart` (và CartProvider gọi khi tải trang để có số trên icon).
- Chưa có giỏ → trả **giỏ rỗng**, không tạo giỏ. Tổng tiền = cộng `unitPriceSnapshot` (giá đã chụp). Chỉ đọc.

### Flow 3 — Xoá khỏi giỏ `DELETE /cart/items/{courseUuid}`
- Tìm món theo **giỏ của Lan (lấy từ token) + khoá** → không xoá được món trong giỏ người khác. Không có → 404/6005.
- Chỉ xoá `cart_items`, **giỏ (`carts`) vẫn còn**.

**Nên nói khi bảo vệ:** giỏ lưu **DB** chứ không session (JWT stateless; DB còn tốt hơn: đồng bộ nhiều thiết bị, không mất khi đăng xuất) — trả lời tiêu chí "lưu giỏ bằng Session" của thang điểm.

---

## 3. Checkout + trang Stripe (Flow 4)

### Màn hình & FE
`/cart`, nút **Checkout** → `POST /orders/checkout` (**không body**, FE không gửi giá → không sửa giá được) → nhận `checkoutUrl` → `window.location.href = checkoutUrl` (rời Unideas, sang trang Stripe).

### Backend `OrderServiceImpl.checkout()` (`@Transactional`) — 4 phần
1. **Lấy giỏ, tính tổng:** không giỏ / giỏ trống → 400/6001. `total` = cộng `unitPriceSnapshot`.
2. **Tạo đơn:** `orders` (status **PENDING**, total, currency; `uuid` từ `@PrePersist`) + mỗi món giỏ → 1 `order_items` **chụp tên** (`courseTitleSnapshot`) **và giá** (`unitPrice`). Đơn = hoá đơn, phải giữ nguyên như lúc mua.
3. **Gọi Stripe tạo trang thanh toán** (`StripeGatewayImpl.createCheckoutSession`):
   - `Mode.PAYMENT`, `successUrl?orderId=…`, `cancelUrl?orderId=…`, `metadata.orderUuid`.
   - Mỗi món 1 line item, **tiền tính bằng cent**: `unitPrice × 100` → `longValueExact()` ($29.99 → 2999; báo lỗi thay vì làm tròn âm thầm).
   - `Session.create(...)` **gọi mạng tới Stripe** (xác thực bằng secret key) → nhận `sessionId` (`cs_test_…`, **lưu vào `orders.provider_session_id`** — sợi chỉ nối với webhook) + `checkoutUrl`.
4. **Dọn giỏ:** `deleteByCartId` (tránh checkout trùng). Trả `OrderCheckoutResponse(orderId, checkoutUrl)`.
- Lỗi Stripe → `StripeException` → **502/8001**; `@Transactional` **rollback** → không có đơn, **giỏ còn nguyên**.

### Chặng 4 — trang Stripe
- Lan nhập thẻ test `4242 4242 4242 4242` trên `checkout.stripe.com`. **Số thẻ không đi qua server Unideas** → không phải lưu/bảo vệ dữ liệu thẻ (PCI DSS do Stripe lo). Gọi là **Stripe Checkout (hosted)**.
- Trả xong → Stripe đưa về `/checkout/success?orderId=…` → trang "Payment successful! … being processed".
- ⚠️ **Trang success KHÔNG phải bằng chứng đã trả tiền** — ai cũng gõ được URL đó. Lúc này DB vẫn PENDING. Chỉ **webhook** mới đổi trạng thái.

---

## 4. Webhook + RabbitMQ (Flow 5)

### Webhook là gì
**Server Stripe tự gọi vào backend** (ngược chiều thường lệ) khi có giao dịch — như ngân hàng tự gọi báo shop "tiền đã về". Lan tắt máy sau khi bấm Pay thì webhook vẫn tới.

Stripe gửi:
```http
POST /api/v1/payments/webhook/stripe
Stripe-Signature: t=1765635600,v1=5257a869...
{ "type": "checkout.session.completed", "data": { "object": { "id": "cs_test_…", "payment_intent": "pi_…", ... } } }
```
- **Không có JWT** → endpoint thêm vào `PUBLIC` trong `SecurityConfig`. Lớp bảo vệ là **chữ ký**, không phải token.
- Controller nhận **`@RequestBody String payload`** (body thô): chữ ký tính trên từng byte, parse thành object rồi đổi lại chuỗi sẽ lệch chữ ký.

### Backend `PaymentServiceImpl.handleStripeWebhook` (`@Transactional`) — 4 phần
1. **Có thật là Stripe không:** `Webhook.constructEvent(payload, signature, webhookSecret)` — tính lại `HMAC-SHA256(whsec, t + "." + body)`; sai → 400 `INVALID_WEBHOOK_SIGNATURE`. Có `t` (thời điểm) trong chữ ký → từ chối request quá cũ (~5 phút) → chống gửi lại webhook cũ.
2. **Sự kiện gì, đơn nào:** `switch` chỉ xử lý `checkout.session.completed` và `checkout.session.expired`, loại khác bỏ qua (vẫn 200). Tìm đơn bằng **`findByProviderSessionId(session.getId())`**. Đơn đã PAID → `return` (**idempotent**: Stripe có thể gửi lại cùng webhook).
3. **Ghi nhận:** đơn → **PAID** + `paidAt`; thêm 1 dòng **`payments`** (SUCCEEDED, `providerPaymentIntentId` = `pi_…`, `amount`, **`rawWebhookPayload`** = nguyên văn Stripe gửi → audit trail khi tranh chấp).
4. **Gửi thư lên RabbitMQ:** `orderEventProducer.publishPaymentSucceeded(order.getUuid())` → trả 200 cho Stripe ngay. **Chưa tạo enrollments ở đây.**

### RabbitMQ — "bưu điện"
📂 `mq/order/OrderMQConfig.java`
| Khái niệm | Giá trị | Nghĩa |
|---|---|---|
| Exchange (quầy nhận thư) | `order.exchange` (Topic) | producer gửi tới đây, không biết thư vào hộp nào |
| Routing key (địa chỉ phong bì) | `order.payment.succeeded` / `order.payment.failed` | |
| Queue (hộp thư) | `q.order-fulfillment` / `q.order-notify` | thư nằm chờ listener |
| Binding (quy tắc phân loại) | succeeded → fulfillment; failed → notify | |

- 📂 `OrderEventProducer`: `rabbitTemplate.convertAndSend(EXCHANGE, ROUTING_KEY, OrderEvent(orderUuid))` — thư **chỉ chứa `orderUuid`**, listener tự đọc DB.
- 📂 `config/RabbitConfig`: `JacksonJsonMessageConverter` → thư dạng **JSON** (đọc được trên UI quản lý RabbitMQ `localhost:15673` khi debug).
- 📂 **`OrderPaidListener.onOrderPaid`** (`@RabbitListener(queues = q.order-fulfillment)`, `@Transactional`): tự chạy khi có thư → tìm đơn (không có → bỏ qua, không làm sập listener) → với mỗi `order_items`: đã có học bạ → `continue` (idempotent lớp 2) → tạo `EnrollmentEntity(user, course, orderItem)`.
- 📂 `EnrollmentEntity`: Day 2A `Long orderItemId` → Day 2B **`@ManyToOne OrderItemEntity orderItem`** (null = ghi danh free).

**Vì sao không tạo enrollments ngay trong webhook:** trả lời Stripe nhanh · tách trách nhiệm (thanh toán vs việc sau thanh toán; thêm việc = thêm listener) · listener lỗi thì thư vẫn còn trong queue để xử lý lại. Mô hình **event-driven**.

### Không trả tiền — `checkout.session.expired` (mặc định sau 24h)
`handleCheckoutExpired`: chỉ xử lý đơn còn PENDING → **FAILED** + `payments` FAILED + thư `order.payment.failed` → 📂 `OrderFailedListener` hiện chỉ `log.info` (gửi email là việc sau — sửa listener, không đụng code thanh toán).

### Bug đã fix `9798ad8` — webhook âm thầm bỏ sót event
- **Triệu chứng:** trả tiền xong, webhook 200, nhưng đơn mãi PENDING, không có khoá học.
- **Nguyên nhân:** tài khoản Stripe dùng **API version mới hơn** thư viện `stripe-java` → `getDataObjectDeserializer().getObject()` trả **rỗng** → code cũ `return` im lặng.
- **Sửa:** `extractSession()` fallback sang **`deserializeUnsafe()`** (cơ chế dự phòng chính thức của Stripe; chỉ cần `id` + `payment_intent` nên an toàn).
- Bài học: chỗ "return im lặng" phải được log.

### Thử webhook khi chạy local
Stripe ngoài internet không gọi được `localhost` → dùng **Stripe CLI**:
```bash
stripe listen --forward-to localhost:8080/api/v1/payments/webhook/stripe
```
Lệnh in ra `whsec_…` → đặt vào `STRIPE_WEBHOOK_SECRET`. Cửa sổ lệnh hiện từng event + mã phản hồi → cũng là cách demo khi bảo vệ.

---

## 5. Hai secret của Stripe — không nhầm với S3

| | `secret-key` (`sk_test_…`) | `webhook-secret` (`whsec_…`) |
|---|---|---|
| Chiều | **Unideas gọi Stripe** | **Stripe gọi Unideas** |
| Lúc nào | Chặng 3, `Session.create` | Chặng 5, webhook |
| Dùng để | **Xác thực** như mật khẩu API (`Authorization: Bearer sk_test_…`) | Stripe **ký**, Unideas **kiểm tra** chữ ký |
| Ai kiểm tra | Stripe | Backend Unideas |

⚠️ Backend **không ký** checkout URL. **Stripe tự tạo** `checkoutUrl`; `secret-key` chỉ để Stripe biết ai đang nhờ.

| | S3 (Day 2A) | Stripe checkout | Stripe webhook |
|---|---|---|---|
| Gọi mạng? | **Không** — backend tự ký URL tại chỗ | **Có** — backend gọi API Stripe | Stripe gọi vào backend |
| Ai tạo URL/request | **Backend** tạo presigned URL | **Stripe** tạo checkout URL | Stripe |
| Secret dùng để | **Ký** URL | **Xác thực** khi gọi API | **Kiểm tra** chữ ký |

**Ý tưởng chung S3 & Stripe:** để dịch vụ chuyên dụng xử lý phần nặng/nhạy cảm (file video / số thẻ) **đi thẳng** với trình duyệt; backend chỉ giữ quyền kiểm soát.
| | S3 | Stripe |
|---|---|---|
| Thứ nặng / nhạy cảm | file video | số thẻ |
| Đi thẳng giữa | trình duyệt ↔ S3 | Lan ↔ Stripe |
| Backend biết kết quả nhờ | **frontend báo lại** (`complete`) → phải "tin" FE | **Stripe báo lại** có chữ ký → đáng tin |

---

## 6. DB qua từng bước

### Stripe (Lan mua Spring Boot $29.99)
| Bước | Bảng thay đổi |
|---|---|
| Trước | tất cả trống; Lan chưa có học bạ Spring Boot |
| 1. Add to cart | `carts` +1 (giỏ Lan) · `cart_items` +1 (Spring Boot, snapshot 29.99) |
| 2. Checkout | `orders` +1 (o-91f, **PENDING**, `provider_session_id = cs_test_a1B2`) · `order_items` +1 (id 77, chụp tên + 29.99) · `cart_items` **xoá** (giỏ vẫn còn) |
| 3. Pay trên Stripe | **không đổi gì** |
| 4. Webhook | `orders` o-91f → **PAID** + `paid_at` · `payments` +1 (SUCCEEDED, `pi_…`, raw payload) |
| 5. RabbitMQ listener | `enrollments` +1 (Lan, Spring Boot, 0%, `order_item = 77`) |
| (nếu không trả, 24h) | `orders` → **FAILED** · `payments` +1 FAILED · không có enrollments |

### S3 (giảng viên thêm bài 2, Lan xem)
| Bước | Bảng thay đổi |
|---|---|
| Trước | `course_videos`: 42 Bài 1, READY, 615s |
| 1. presign | `course_videos` +1 (43, Bài 2, key `courses/b2e9/videos/43`, **PENDING**, order_index 1) |
| 2. PUT lên S3 | **không đổi** (file nằm S3) |
| 3. complete | 43: duration 530, **READY** |
| 4. Lan mở trang học | **không đổi** (kiểm tra `enrollments`, ký link GET) |
| 5. Xem 42 tới giây 560 | `video_progress` +1 (42, 560, completed) · `enrollments` 50% (1/2) |
| 6. Xem xong 43 | `video_progress` +1 (43, completed) · `enrollments` **100%** + `completed_at` |

### Quan hệ bảng
```
users
 ├── carts ── cart_items ── courses           (tạm, dọn khi checkout)
 ├── orders ── order_items ── courses         (vĩnh viễn, chụp tên + giá)
 │      └── payments                          (biên lai từ webhook)
 └── enrollments ── courses                   (học bạ)
        │   └── order_item (null nếu khoá free)
        └── video_progress ── course_videos   (tiến độ từng bài)
```

---

## 7. Xem đơn hàng (Flow 6–9)

📂 `controller/OrderController.java`, `OrderServiceImpl`, `mappers/OrderMapper.java`, `PaymentController`, `PaymentServiceImpl.paymentsForOrder`. Tất cả **chỉ đọc**.

| Flow | Màn hình | Request | Quyền | Ghi chú |
|---|---|---|---|---|
| 6 | **My Orders** `/orders` | `GET /orders/mine?page&size` | `@PreAuthorize` STUDENT; "của tôi" từ token | phân trang `Pageable` + `PageResponse`, mới nhất lên đầu; `OrderSummaryResponse` không có danh sách khoá |
| 7 | **Order details** `/orders/{id}` | `GET /orders/{uuid}` | không `@PreAuthorize`; service `requireOwnerOrAdmin` → 403/7002 (chống IDOR) | items lấy từ **snapshot** `order_items` (tên/giá lúc mua), không đọc `courses`; FAILED không có `paidAt` (ẩn) |
| 8 | **Admin / Orders** `/admin/orders` | `GET /orders?status=PAID&page&size` | `@PreAuthorize` ADMIN | Spring tự chuyển `"PAID"` → enum; có status → `findByStatus`, không → `findAll` |
| 9 | (chưa có màn hình) | `GET /payments/order/{uuid}` | chủ đơn / admin (kiểm tra chép y hệt `requireOwnerOrAdmin`) | trả biên lai, **không** trả `rawWebhookPayload`; FE có `ordersApi.paymentsForOrder` nhưng chưa trang nào gọi |

---

## 8. Config

- **`pom.xml`:** `com.stripe:stripe-java`, `spring-boot-starter-amqp` (RabbitMQ).
- **`application.properties`:**
  ```properties
  app.stripe.secret-key=${STRIPE_SECRET_KEY:sk_test_dev_placeholder}
  app.stripe.webhook-secret=${STRIPE_WEBHOOK_SECRET:whsec_dev_placeholder}
  app.stripe.success-url=${STRIPE_SUCCESS_URL:http://localhost:3000/checkout/success}
  app.stripe.cancel-url=${STRIPE_CANCEL_URL:http://localhost:3000/checkout/cancel}
  ```
  Secret qua biến môi trường như S3. `sk_test_` = chế độ thử, tiền giả.
- **`StripeGatewayImpl`:** `@PostConstruct init() { Stripe.apiKey = secretKey; }`.
- **`StripeGateway` (interface):** bọc static call `Session.create` / `Webhook.constructEvent` → `OrderServiceImpl`/`PaymentServiceImpl` phụ thuộc interface → **test bằng Mockito không cần mạng / tài khoản Stripe** (không mock được static method của thư viện ngoài).
- **`SecurityConfig`:** thêm `/payments/webhook/stripe` vào `PUBLIC`.
- **`RabbitConfig`:** message converter JSON. **`OrderMQConfig`:** exchange, 2 queue, 2 binding.
- **ErrorCode mới:** 6001 CART_EMPTY · 6002 COURSE_ALREADY_IN_CART · 6003 COURSE_ALREADY_OWNED · 6004 CANNOT_ADD_FREE_COURSE_TO_CART · 6005 CART_ITEM_NOT_FOUND · 7001 ORDER_NOT_FOUND · 7002 ORDER_NOT_OWNER · 8001 PAYMENT_PROVIDER_ERROR (502) · INVALID_WEBHOOK_SIGNATURE.

---

## 9. Điểm yếu / hướng cải tiến

**Giỏ hàng**
- Tiền tệ cố định USD; `removeItem` luôn trả "USD", `getCart` lấy theo khoá đầu.
- Học viên mới thêm giỏ ở 2 tab cùng lúc → 2 lần tạo giỏ → `UNIQUE user_id` → 500.
- Tên path `{courseId}` thực chất là uuid khoá → nên đặt `courseUuid`.

**Checkout**
- Gọi Stripe qua mạng **bên trong `@Transactional`** → giữ kết nối DB trong lúc chờ (liên hệ bài `open-in-view` Day 1).
- **Giỏ bị xoá ngay khi checkout**, trước khi trả tiền → Lan huỷ trên Stripe quay về thì giỏ trống.
- Đơn bỏ ngang chỉ thành FAILED khi Stripe gửi `expired` (mặc định 24h).

**Webhook / RabbitMQ**
- Gửi thư RabbitMQ **trong lúc transaction chưa commit** → nếu rollback sau đó, listener vẫn có thể đã tạo học bạ. Cách chuẩn: **transactional outbox** (ghi thư vào DB cùng transaction, tiến trình riêng gửi lên RabbitMQ).
- `OrderFailedListener` mới chỉ log, chưa gửi email.

**Xem đơn**
- `?status=ABC` → không chuyển được enum → 500 (nên 400).
- Kiểm tra chủ đơn bị chép ở 2 service.

---

## 10. Câu trả lời ngắn khi bảo vệ

- **Vì sao giỏ lưu DB mà không session?** — App dùng JWT stateless; lưu DB còn đồng bộ được nhiều thiết bị, không mất khi đăng xuất.
- **Vì sao chụp giá / tên (snapshot)?** — Giỏ và hoá đơn phải giữ nguyên giá/tên lúc thêm/mua; giảng viên đổi sau không ảnh hưởng.
- **Vì sao dùng trang thanh toán của Stripe?** — Số thẻ không đi qua server Unideas nên không phải lưu/bảo vệ dữ liệu thẻ (PCI DSS do Stripe lo).
- **Trang success có phải là đã trả tiền?** — Không. Ai cũng gõ được URL đó. Chỉ webhook có chữ ký của Stripe mới đổi đơn sang PAID.
- **Webhook public thì ai cũng gọi được?** — Gọi được nhưng bị chặn: backend kiểm tra chữ ký HMAC bằng webhook secret, có cả timestamp chống gửi lại.
- **Hai secret khác nhau thế nào?** — Secret key để backend gọi Stripe (Stripe tự tạo checkout URL); webhook secret để Stripe ký và backend xác minh webhook.
- **Stripe gửi webhook 2 lần thì sao?** — Idempotent 2 lớp: đơn đã PAID thì bỏ qua; listener gặp học bạ đã có thì bỏ qua.
- **Vì sao dùng RabbitMQ?** — Webhook trả lời Stripe nhanh; tách việc "ghi nhận thanh toán" khỏi "việc sau thanh toán" (tạo học bạ, thông báo); listener lỗi thì thư vẫn còn để xử lý lại.
- **Bug đáng kể nhất?** — `9798ad8`: API version tài khoản Stripe mới hơn thư viện → event bị đọc rỗng → return im lặng → đơn kẹt PENDING; sửa bằng `deserializeUnsafe()`.
