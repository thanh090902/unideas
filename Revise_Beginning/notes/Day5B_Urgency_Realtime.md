# Day 5B — Phát hiện khẩn cấp + realtime WebSocket/STOMP + SLA job + email

> Làm lại **phần còn lại** của commit gốc `3f56b8a` (Add Week 3: course discussion with AI
> moderation, urgency detection & realtime alerts) — phần đã tạm hoãn ở Day 5A. Chỉ lấy
> **backend**, không có frontend (instructor urgency dashboard, hand-rolled STOMP client) vì
> `Revise_Beginning` chưa có frontend — dồn lại 1 lần cuối theo `NOTES.md`.
>
> **Khác 1 chỗ so với bản gốc `3f56b8a`** (đã hỏi và được đồng ý trước khi code): `UrgentNotification
> Listener.onUrgentDetected()` được thêm `@Transactional` ngay từ đầu — xem mục 5.

## 1. Mục tiêu

Khi AI (`/detect-urgency`, Day 5A) phát hiện 1 bài thảo luận **khẩn cấp** (ví dụ nhắc tới tự hại bản
thân), hệ thống phải:
1. Tạo 1 bản ghi "canh báo" (`UrgencyEscalationEntity`) gắn với giảng viên phụ trách khoá học đó.
2. Báo giảng viên **gần như ngay lập tức** qua kênh realtime (WebSocket), không bắt họ phải tự vào
   check trang thảo luận.
3. Nếu sau 1 khoảng thời gian (SLA, mặc định 120 phút) mà giảng viên vẫn chưa "xác nhận đã xem"
   (`acknowledge`), hệ thống tự gửi email nhắc — lưới an toàn cuối cùng phòng trường hợp giảng viên
   không online để nhận WebSocket.

## 2. Vì sao tách luồng báo tin qua RabbitMQ thay vì gọi thẳng `SimpMessagingTemplate` trong
`CoursePostServiceImpl.create()`

- **Tách I/O chậm/không chắc chắn khỏi request tạo bài** — giống hệt tinh thần `OrderPaidListener`
  (Day 2B) và `CertificateMintListener` (Day 4C): việc tạo escalation + gửi WebSocket không nên nằm
  trong transaction tạo bài viết, lỡ gửi WS lỗi cũng không được làm rollback cả bài viết.
- **Producer** (`UrgencyEventProducer`, gọi trong `CoursePostServiceImpl.create()`) chỉ việc đẩy 1
  message nhỏ (`UrgentDetectedEvent{escalationId}`) vào `urgency.exchange`, trả lời HTTP ngay — không
  đợi WebSocket gửi xong.
- **Consumer** (`UrgentNotificationListener`, `@RabbitListener`) chạy độc lập, đọc lại escalation từ
  DB bằng `escalationId` (không nhét cả object lồng nhau vào message — tránh payload phình to và
  tránh dữ liệu cũ nếu record bị sửa giữa chừng), build `UrgentAlertMessage` rồi
  `simpMessagingTemplate.convertAndSend("/topic/instructor.{uuid}.urgent", ...)`.

## 3. WebSocket/STOMP hoạt động thế nào (không dùng SockJS)

- `WebSocketConfig` bật `@EnableWebSocketMessageBroker`, đăng ký endpoint thuần `/ws` (không bọc
  SockJS — SockJS chỉ cần khi phải hỗ trợ trình duyệt/mạng chặn WebSocket thật, đồ án không cần) và
  dùng **SimpleBroker nội bộ của Spring** (`enableSimpleBroker("/topic")`) thay vì relay qua broker
  STOMP ngoài (Amazon MQ bản managed không có STOMP plugin sẵn) — hạn chế đã biết: SimpleBroker chỉ
  chạy đúng khi app là **1 instance duy nhất** (không scale ngang được cho kênh WS này), chấp nhận
  được ở quy mô đồ án.
- **Xác thực ở tầng STOMP, không qua `SecurityConfig` HTTP bình thường**: request handshake HTTP ban
  đầu (`GET /ws`) không mang JWT (browser WebSocket API không cho set custom header lúc handshake),
  nên phải mở `/ws/**` public trong `SecurityConfig`, rồi tự xác thực lại ở frame STOMP `CONNECT`
  (`StompAuthChannelInterceptor.handleConnect`) — đọc header `Authorization: Bearer ...` **bên trong
  frame STOMP** (STOMP cho phép custom header ở `CONNECT`, khác hẳn giới hạn của HTTP handshake).
- **Phân quyền subscribe**: 1 giảng viên chỉ được nghe đúng topic của **chính họ**
  (`/topic/instructor.{instructorUuid}.urgent`) — `StompAuthChannelInterceptor.handleSubscribe` so
  UUID trong URL topic với UUID của user đã xác thực ở bước CONNECT (hoặc cho qua nếu là ADMIN).
  Không có bước này, giảng viên A có thể đoán UUID của giảng viên B rồi nghe lén cảnh báo của người
  khác.

## 4. Vì sao SLA job dùng `@Scheduled` quét định kỳ, không dùng delayed-message của RabbitMQ

RabbitMQ chuẩn (và dịch vụ managed như Amazon MQ) **không có delayed-exchange** built-in để "hẹn giờ"
1 message bắn ra sau N phút — phải cài thêm plugin riêng (`rabbitmq_delayed_message_exchange`), không
có sẵn trên môi trường managed. Giải pháp: quét định kỳ mỗi phút
(`@Scheduled(fixedRate = 60000)` trong `UrgencyServiceImpl.escalateOverdueAlerts()`), giống hệt pattern
đã dùng ở `ExamServiceImpl.autoSubmitExpiredAttempts()` (Day 3B) — lấy toàn bộ escalation **chưa ai
acknowledge, chưa từng gửi email** (`findByAcknowledgedAtIsNullAndEscalatedEmailSentAtIsNull`), rồi so
`notifiedInstructorAt + slaMinutes` với `now()` **ở tầng Java** (không gộp được vào 1 điều kiện SQL
chung vì `sla_minutes` lưu riêng từng dòng, có thể khác giá trị cấu hình hiện tại nếu config đổi sau).

`escalated_email_sent_at` đảm bảo **chỉ gửi email escalation đúng 1 lần** cho mỗi cảnh báo — không
spam lại mỗi phút nếu giảng viên vẫn chưa xem.

## 5. Bug thật đã gặp khi thử sống: thiếu `@Transactional` ở `UrgentNotificationListener`

Khi test thật (tạo 1 bài urgent qua API, theo dõi log), `@RabbitListener` **crash** ngay:
```
org.hibernate.LazyInitializationException: Could not initialize proxy
[...CoursePostEntity#4] - no session
	at ...UrgentNotificationListener.onUrgentDetected(UrgentNotificationListener.java:27)
```
- **Nguyên nhân**: `UrgencyEscalationRepository.findById(...)` tự chạy trong transaction riêng của nó
  (mặc định của `SimpleJpaRepository`) rồi **đóng session ngay khi trả kết quả** — object escalation
  trả về là **detached**. Dòng tiếp theo `escalation.getPost().getContent()` cần load lazy
  (`@OneToOne(fetch = LAZY)` trên `UrgencyEscalationEntity.post`) nhưng không còn session nào để query
  thêm → ném exception.
- **Hậu quả nếu không sửa**: consumer crash → RabbitMQ **requeue vô hạn** message đó (không có
  retry-limit/DLQ cấu hình) — tính năng cảnh báo khẩn cấp coi như không hoạt động dù AI vẫn phát hiện
  đúng.
- **Đây là bug có thật trong chính commit gốc `3f56b8a`** — xác nhận bằng cách đọc lại lịch sử: commit
  `b465fd7` (thuộc Day 6, lúc làm lại email branded) mới thêm đúng 1 dòng `@Transactional` vào method
  này, dù message commit không hề nhắc đây là sửa bug (chỉ nói đổi sang email có branding).
- **Quyết định cho Revise_Beginning**: thay vì tái hiện y hệt bug rồi chờ "sửa lại ở Day 6" như lịch
  sử thật, đã hỏi và được đồng ý **pull-forward đúng 1 dòng `@Transactional`** ngay tại Day 5B — vì
  không có nó thì toàn bộ luồng cảnh báo realtime (lý do tồn tại của Day 5B) không chạy được, dù đúng
  thiết kế trên giấy. Đây là lựa chọn thực dụng, không phải "tự ý sửa cho đẹp" — khác với các lần
  trước trong đồ án này chỉ tái hiện đúng bug gốc khi bug đó không chặn được việc kiểm thử sống của
  chính ngày hôm đó.

## 6. Entity, ErrorCode, cấu hình mới

- `UrgencyEscalationEntity` (bảng `urgency_escalations`, đã tạo sẵn từ `V11` ở Day 5A): `post`
  (`@OneToOne`, unique — mỗi bài viết tối đa 1 escalation), `instructor` (**chụp lại** tại thời điểm
  tạo, không đọc lại `course.instructor` mỗi lần — để lịch sử không đổi nếu quyền sở hữu khoá học đổi
  sau), `notifiedInstructorAt`, `slaMinutes`, `acknowledgedAt`/`acknowledgedBy` (null nếu chưa xử lý),
  `escalatedEmailSentAt` (null = chưa gửi email nhắc).
- ErrorCode domain `URGENCY (10000)`: `URGENCY_ESCALATION_NOT_FOUND(10001)`,
  `URGENCY_NOT_OWNER(10002)` (không phải giảng viên sở hữu cảnh báo này), `URGENCY_ALREADY_
  ACKNOWLEDGED(10003)`.
- `application.properties`: `app.urgency.sla-minutes` (mặc định 120 phút), `app.urgency.mail-from`.
- `pom.xml`: thêm `spring-boot-starter-websocket` (dependency mới duy nhất của Day 5B).
- `SecurityConfig`: thêm `/ws/**` vào danh sách public (lý do xem mục 3).

## 7. API mới

| Method | Path | Quyền | Mô tả |
|---|---|---|---|
| `GET` | `/urgency?onlyPending=true/false` | `ROLE_INSTRUCTOR`, `ROLE_ADMIN` | Admin thấy toàn bộ hệ thống; giảng viên chỉ thấy cảnh báo của khoá học mình phụ trách |
| `PATCH` | `/urgency/{id}/acknowledge` | Giảng viên sở hữu cảnh báo, hoặc Admin | Đánh dấu đã xem — dừng đồng hồ SLA, không bao giờ gửi email nhắc nữa cho cảnh báo này |

## 8. Test

**`UrgencyServiceImplTest` (11 case, mới):** admin thấy tất cả / giảng viên chỉ thấy của mình; lọc
`onlyPending`; acknowledge thành công (đúng chủ, admin), bị chặn (`URGENCY_NOT_OWNER`,
`URGENCY_ALREADY_ACKNOWLEDGED`, không tìm thấy); SLA job gửi email khi quá hạn, bỏ qua khi chưa quá
hạn, và **vẫn đánh dấu đã gửi dù `mailSender` ném lỗi** (fail-gracefully — 1 lần gửi email lỗi không
được làm treo cả vòng quét các cảnh báo khác).

**`CoursePostServiceImplTest`** (khôi phục lại case đã rút gọn ở Day 5A): `create_createsEscalation
AndPublishesEvent_whenAiDetectsUrgent` — bài urgent phải tạo đúng `UrgencyEscalationEntity` (đúng
giảng viên, đúng `slaMinutes` từ cấu hình) **và** gọi `urgencyEventProducer.publishUrgentDetected()`;
bài không urgent thì **không** đụng tới cả 2 bean này (`never()`).

Kết quả: **134/134 test backend pass** (11 test mới).

## 9. Thử thật end-to-end

Chạy backend (`SERVER_PORT=8090`) + ai-service thật (Groq key thật), dùng `curl` để tạo bài + 1 script
Node nhỏ (`ws` package) tự dựng frame STOMP thô để đóng vai giảng viên đang mở tab urgency dashboard:

| Kịch bản | Kết quả thực tế |
|---|---|
| Đăng bài khẩn cấp thật (nội dung tự hại bản thân) | `isUrgent=true`, escalation được tạo trong DB với `slaMinutes=120` |
| Giảng viên `CONNECT` qua STOMP với JWT thật | Nhận `CONNECTED`, đúng `user-name` |
| Giảng viên `SUBSCRIBE` đúng topic của mình, rồi học viên đăng bài khẩn cấp mới | Nhận được `MESSAGE` frame gần như ngay lập tức, đúng payload (`escalationUuid`, `courseTitle`, `postContentPreview`) |
| Học viên khác (role STUDENT) thử `SUBSCRIBE` topic của giảng viên | Bị server đóng kết nối với `ERROR: Not allowed to subscribe to this topic` |
| `GET /urgency?onlyPending=true` (giảng viên) | Thấy đúng 2 cảnh báo vừa tạo |
| `PATCH /urgency/{id}/acknowledge` | Trả về `acknowledgedAt`/`acknowledgedByName` đúng, cảnh báo biến mất khỏi `onlyPending=true` |
| Học viên (role STUDENT) gọi `GET /urgency` | `403 FORBIDDEN` (đúng, `@PreAuthorize` cấp controller) |
| Trước khi vá bug mục 5 | Consumer crash `LazyInitializationException`, message kẹt lại hàng đợi `q.urgent-notify` |
| Sau khi vá | Hàng đợi về `0` message, không còn exception trong log |

## 10. Hỏi đáp khi bảo vệ đồ án

**Q: Vì sao không gửi thẳng email ngay khi phát hiện urgent, phải đợi SLA hết hạn mới gửi?**
A: WebSocket đã báo **ngay lập tức** nếu giảng viên đang online — email chỉ là lưới an toàn **thứ
2**, dành cho trường hợp giảng viên không mở tab/không online lúc đó. Gửi email ngay lập tức mỗi lần
sẽ gây phiền (spam) cho trường hợp giảng viên đang online và đã xử lý ngay qua WebSocket.

**Q: SimpleBroker có nhược điểm gì so với dùng 1 message broker STOMP thật (vd RabbitMQ có plugin
STOMP)?**
A: Chỉ chạy đúng khi backend là **1 instance** — nếu scale ngang nhiều instance, giảng viên connect
vào instance A nhưng message lại được publish từ instance B thì sẽ không nhận được (mỗi
SimpleBroker chỉ biết các session đang connect trực tiếp vào chính nó). Đồ án chạy 1 instance nên
chấp nhận được; lên production thật với nhiều instance sẽ cần relay qua broker ngoài hỗ trợ STOMP.

**Q: Vì sao phải "chụp lại" (snapshot) giảng viên vào `UrgencyEscalationEntity.instructor` thay vì cứ
join qua `post.course.instructor` mỗi lần cần?**
A: Nếu sau này khoá học đổi giảng viên phụ trách, các cảnh báo **cũ** vẫn phải gắn với giảng viên đã
nhận thông báo tại thời điểm đó — không được "dịch chuyển" lịch sử theo chủ sở hữu mới, nếu không
một cảnh báo đã được giảng viên cũ acknowledge có thể đột nhiên "thuộc về" giảng viên mới một cách vô
lý.
