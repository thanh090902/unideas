# Day 2B — Cart, Order checkout, Stripe webhook (commit `8eaf465` + `9798ad8`)

> Note tinh gọn, chỉ ghi ý quan trọng nhất để ôn nhanh trước khi bảo vệ.

## 1. V3 migration — 5 bảng mới

| Bảng | Vai trò |
|---|---|
| `carts` | 1 cart / user (giỏ hàng đang mở) |
| `cart_items` | Item trong giỏ — có `unit_price_snapshot` (chốt giá lúc thêm vào giỏ, không đọc giá live của course) |
| `orders` | Đơn hàng — `status` (`PENDING/PAID/FAILED`), `provider_session_id` (Stripe Checkout Session id) |
| `order_items` | Snapshot từng course trong 1 đơn hàng đã checkout |
| `payments` | Lịch sử thanh toán — lưu nguyên `raw_webhook_payload` để audit/debug sau này |

**Hoàn thiện FK bỏ ngỏ từ Day 2A:** `enrollments.order_item_id` giờ có `@ManyToOne` + `@JoinColumn` thật tới `order_items` (Day 2A chỉ khai báo cột, không FK, vì bảng này chưa tồn tại lúc đó) — đúng pattern Flyway đã nói trước: thêm constraint ở migration sau, không sửa `V2`.

## 2. Luồng checkout — từ giỏ hàng tới ghi danh

```
CartController (add/remove)
        │
        ▼
OrderController.checkout()
  1. Đọc cart_items của user hiện tại, tính total (snapshot giá)
  2. Tạo Order (PENDING) + OrderItem cho từng course
  3. Gọi StripeGateway.createCheckoutSession(order, items) → nhận session id + checkoutUrl
  4. Lưu provider_session_id vào Order
  5. Xoá cart_items (tránh checkout trùng)
  6. Trả checkoutUrl cho client redirect sang Stripe
        │
        ▼ (người dùng thanh toán trên Stripe)
        ▼
PaymentController (webhook) → PaymentServiceImpl.handleStripeWebhook()
  - Verify chữ ký webhook (StripeGateway.parseWebhookEvent) → sai chữ ký → 8002 INVALID_WEBHOOK_SIGNATURE
  - checkout.session.completed → Order.status = PAID, tạo Payment(SUCCEEDED), publish OrderEvent "paid"
  - checkout.session.expired   → Order.status = FAILED, tạo Payment(FAILED), publish OrderEvent "failed"
        │
        ▼ (RabbitMQ, bất đồng bộ)
        ▼
OrderPaidListener (@RabbitListener)
  - Với từng OrderItem: nếu user CHƯA enroll course đó → tạo Enrollment (orderItem = item này)
  - Idempotent: check existsByUserIdAndCourseId trước khi tạo — Stripe có thể gửi lại webhook,
    không được tạo Enrollment trùng
OrderFailedListener — hiện chỉ log, chưa gửi email (biết trước, chưa làm — ghi rõ trong README)
```

## 3. `StripeGateway` — bọc static call của Stripe SDK để test được

Stripe SDK dùng static method (`Session.create(...)`, `Webhook.constructEvent(...)`) — không mock được bằng Mockito thông thường. Giải pháp: 1 interface `StripeGateway` bọc các static call này, `StripeGatewayImpl` implement thật, test mock qua interface. Đây là pattern "wrap static call sau 1 interface" — áp dụng khi cần test code gọi thư viện ngoài có API tĩnh.

## 4. Bug đã fix (`9798ad8`) — webhook âm thầm bỏ sót event

**Triệu chứng:** Order thanh toán thành công trên Stripe nhưng mãi kẹt ở `PENDING`, không enroll — webhook vẫn trả `200` (Stripe tưởng xử lý xong), log không có gì bất thường.

**Nguyên nhân:** `event.getDataObjectDeserializer().getObject()` trả về **rỗng** (`Optional.empty()`) khi `apiVersion` của event (do tài khoản Stripe của bạn quyết định) khác với version mà SDK `stripe-java:29.0.0` được pin cứng — đây là hành vi đã biết của thư viện, không phải lỗi request, và **rất dễ xảy ra thật** vì API version của tài khoản Stripe thay đổi độc lập với SDK.

**Fix:** `extractSession()` fallback sang `deserializer.deserializeUnsafe()` khi `getObject()` rỗng — đây là cơ chế dự phòng chính thức Stripe tài liệu hoá cho đúng trường hợp version-mismatch này.

**Test thêm:** regression test tái hiện đúng case `getObject()` rỗng (mock `deserializeUnsafe()` làm fallback) — không chỉ test happy path như trước.

## 5. ErrorCode domain mới

`6000` cart (`CART_EMPTY`, `COURSE_ALREADY_IN_CART`, `COURSE_ALREADY_OWNED`, `CANNOT_ADD_FREE_COURSE_TO_CART`, `CART_ITEM_NOT_FOUND`) · `7000` order (`ORDER_NOT_FOUND`, `ORDER_NOT_OWNER`) · `8000` payment (`PAYMENT_PROVIDER_ERROR`, `INVALID_WEBHOOK_SIGNATURE`).

## 6. Câu hỏi hay gặp khi bảo vệ

- **Vì sao `cart_items` lưu `unit_price_snapshot` thay vì đọc giá live từ `courses`?** — Giá course có thể đổi giữa lúc thêm vào giỏ và lúc checkout; chốt giá tại thời điểm thêm vào giỏ để tránh tranh chấp "giá lúc tôi mua khác giá hiện tại".
- **Vì sao tạo Enrollment qua RabbitMQ (bất đồng bộ) thay vì tạo thẳng trong webhook handler?** — Tách trách nhiệm: webhook chỉ lo xác nhận thanh toán nhanh, trả `200` cho Stripe sớm; việc fulfillment (tạo Enrollment) xử lý riêng, có thể retry độc lập nếu lỗi mà không ảnh hưởng tới việc Stripe coi webhook đã nhận thành công.
- **Idempotency ở đâu, vì sao cần?** — 2 chỗ: (1) webhook handler check `order.getStatus() == PAID` trước khi xử lý lại (Stripe có thể gửi lại cùng 1 event); (2) `OrderPaidListener` check `existsByUserIdAndCourseId` trước khi tạo Enrollment. Cả hai đều phòng trường hợp Stripe retry webhook do timeout/network, không phải giả định lý thuyết.
- **`getObject()` rỗng khác gì null vì event sai?** — Không phải lỗi dữ liệu, chỉ là SDK không tự deserialize được do lệch version — vẫn còn cách lấy dữ liệu qua `deserializeUnsafe()`, không nên coi là "không có session" rồi bỏ qua.
