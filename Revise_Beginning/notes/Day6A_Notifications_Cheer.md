# Day 6A — Thông báo (chuông) + Instructor Cheer (backend only)

> Làm lại **một phần backend** của commit gốc `d785abf` — chỉ lấy notifications + cheer, **bỏ**
> email verification (V17) và OAuth2 (V18), để dành Day 6B. Email vẫn dùng `JavaMailSender`/SMTP
> hiện có (không chuyển sang Resend). **Khác bản gốc 1 chỗ** (đã hỏi và được xác nhận): bản gốc gỡ
> bỏ hoàn toàn `assertCanAccessDiscussion()` (mở thảo luận cho mọi người đã đăng nhập) — Revise_Beginning
> **giữ nguyên** check ghi danh của Day 5D, chỉ thêm lời gọi `notificationService` vào sau.

## Mục tiêu

Học viên/giảng viên nhận được thông báo chuông + đẩy realtime khi có bài/bình luận mới liên quan
tới mình, và giảng viên có thể bấm 1 nút "cổ vũ" để báo + gửi email động viên cho cả lớp.

## Bảng mới

- `notifications` (V15): `recipient_id`, `type` (`NEW_POST`/`NEW_COMMENT`/`POST_FLAGGED`/`CHEER`),
  `course_id`, `post_id` (nullable từ V16), `triggered_by_id`, `preview_text`, `is_urgent`, `read_at`.
- `course_cheers` (V16): `course_id`, `instructor_id`, `message`, `created_at` — 1 dòng mỗi lần bấm
  cổ vũ (audit), MQ event chỉ mang `cheerId`, listener tự truy lại danh sách học viên enroll.

## Endpoint mới

| Method | Path | Quyền |
|---|---|---|
| `GET` | `/notifications` | Bất kỳ user đã đăng nhập (xem thông báo của chính mình, tối đa 50) |
| `GET` | `/notifications/unread-count` | Bất kỳ user đã đăng nhập |
| `PATCH` | `/notifications/{uuid}/read` | Bất kỳ user đã đăng nhập (chỉ đánh dấu được thông báo của chính mình) |
| `PATCH` | `/notifications/read-all` | Bất kỳ user đã đăng nhập |
| `POST` | `/courses/{uuid}/cheer` | `ROLE_INSTRUCTOR` (chủ khoá học) hoặc `ROLE_ADMIN` |

Kênh WebSocket mới: `/topic/user.{uuid}.notifications` — chỉ chính chủ hoặc `ADMIN` được subscribe
(bảo vệ trong `StompAuthChannelInterceptor`).

## File → hàm chính

- `NotificationEntity`/`NotificationType` — model thông báo nhẹ, tách biệt `UrgencyEscalationEntity`.
- `NotificationRepository.findByRecipient_IdOrderByCreatedAtDesc/countByRecipient_IdAndReadAtIsNull/findByUuidAndRecipient_Id/findByRecipient_IdAndReadAtIsNull` — 4 câu truy vấn phục vụ đúng 4 endpoint.
- `NotificationServiceImpl.notifyNewPost()` — báo giảng viên bài mới (trừ khi tự đăng), gắn loại `POST_FLAGGED` nếu bị AI từ chối.
- `NotificationServiceImpl.notifyNewComment()` — báo giảng viên + tác giả bài + mọi người đã từng comment, trừ chính người vừa comment.
- `NotificationServiceImpl.notifyCheer()` — báo 1 học viên, không gắn `post` (null).
- `NotificationServiceImpl.createAndPush()` — lưu DB + đẩy `NotificationEventMessage` qua `/topic/user.{uuid}.notifications`.
- `NotificationController` — 4 endpoint REST ở trên.
- `CourseCheerEntity`/`CourseCheerRepository` — audit mỗi lần cổ vũ.
- `CheerServiceImpl.cheer()` — check quyền chủ khoá/admin, lưu `CourseCheerEntity`, gọi `notificationService.notifyCheer()` cho từng học viên enroll, publish `CheerEventProducer.publishCheerSent()`.
- `mq/cheer/CheerMQConfig` — khai báo `cheer.exchange`/`q.cheer-email`.
- `mq/cheer/CheerEventProducer.publishCheerSent()` — đẩy `CheerSentEvent{cheerId}`.
- `mq/cheer/CheerEmailListener.onCheerSent()` — tự truy lại danh sách enroll tại thời điểm xử lý, gửi email `SimpleMailMessage` (fail-gracefully từng địa chỉ lỗi).
- `CourseController.cheer()` — endpoint `POST /courses/{uuid}/cheer`.
- `PostCommentRepository.findDistinctAuthorIdsByPost_Id()` — tính "người đã tham gia thread".
- `EnrollmentRepository.findByCourse_Id()` — danh sách học viên enroll 1 khoá (dùng cho cả cheer in-app lẫn email).

## Nối vào code cũ ở đâu

- `CoursePostServiceImpl.create()` — sau `publishDiscussionEvent(...)` thêm `notificationService.notifyNewPost(post)`; `assertCanAccessDiscussion()` **giữ nguyên** (khác bản gốc, xem đầu file).
- `PostCommentServiceImpl.create()` — sau khi gửi `DiscussionEventMessage` thêm `notificationService.notifyNewComment(comment)`; `assertCanAccessDiscussion()` giữ nguyên.
- `StompAuthChannelInterceptor.handleSubscribe()` — thêm nhánh match `USER_NOTIFICATIONS_TOPIC_PATTERN`, gọi `handleUserNotificationsTopicSubscribe()` (logic y hệt `handleUrgentTopicSubscribe`: chính chủ hoặc admin); 2 nhánh cũ (urgent/discussion) không đổi.
- `CourseController` — thêm field `CheerService cheerService` + 1 endpoint mới, không đụng các endpoint cũ.
- `ErrorCode` — thêm `CHEER_NOT_ALLOWED(5012)` vào domain COURSE (5000), domain `NOTIFICATION (14000)` mới với `NOTIFICATION_NOT_FOUND(14001)`; **giữ nguyên** `DISCUSSION_ACCESS_DENIED(12005)` (bản gốc xoá code này vì gỡ enrollment check, Revise_Beginning không gỡ nên vẫn cần).

## Điểm yếu

1. **`notifyNewComment()` chạy N lần `createAndPush()` tuần tự trong 1 transaction** — nếu 1 thread
   có rất nhiều người từng comment, tạo bài có thể chậm tuyến tính theo số người nhận; chấp nhận
   được ở quy mô đồ án, nhưng không scale tốt cho thread hàng trăm người tham gia.
2. **Cheer gửi email đồng bộ-tuần-tự trong `CheerEmailListener`** (1 instructor cổ vũ → N email gửi
   lần lượt trong 1 lần xử lý message) — nếu SMTP chậm, cả lô học viên phải chờ xử lý xong message
   đó mới tới message cheer tiếp theo (không có concurrency/pool riêng cho việc gửi mail).
