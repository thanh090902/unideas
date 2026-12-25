# Day 5C + 5D — Fix timezone bài thi & mở rộng discussion (backend only)

## 1. Day 5C — Fix exam attempt hết hạn ngay do lệch múi giờ (`df1ced7`)

**Mục tiêu:** sửa bug thật trên production — vừa bắt đầu làm bài thi là bị tự nộp 0 điểm.

**Nguyên nhân:** `ExamAttemptEntity.expiresAt` là `LocalDateTime` (không mang múi giờ). Backend
chạy trên Render (UTC) tính `now().plusMinutes(...)`, serialize ra chuỗi ISO **không có hậu tố
`Z`/offset**. Trình duyệt ở Việt Nam (UTC+7) `new Date(expiresAt)` parse chuỗi đó như **giờ địa
phương của máy client** thay vì UTC → đồng hồ đếm ngược đọc ra số âm/0 giây ngay khi vừa bắt đầu →
tự động nộp bài (`finishAttempt()`).

**Fix:** đổi `expiresAt` sang `Instant` (mốc tuyệt đối UTC, Jackson serialize ra đúng hậu tố `Z`) ở
cả 3 nơi: entity, tham số query repository, và DTO trả về cho frontend. `startedAt`/`submittedAt`
**không đổi** (chỉ hiển thị, không dùng để tính hết hạn phía client).

**Bảng mới:** không có — chỉ `ALTER COLUMN` (migration `V12`): `exam_attempts.expires_at` từ
`TIMESTAMP` → `TIMESTAMPTZ` (`AT TIME ZONE 'UTC'` chỉ gắn lại đúng nhãn, không đổi giá trị thực vì
dữ liệu cũ vốn đã được ghi bởi backend chạy UTC).

**Endpoint mới:** không có — vẫn các endpoint exam cũ (`POST /exams/{uuid}/start`,
`POST /exam-attempts/{uuid}/answer`), chỉ đổi kiểu dữ liệu field `expiresAt`.

**File → hàm chính:**
- `entities/assessment/ExamAttemptEntity.java` — field `expiresAt` (`Instant`).
- `repositories/assessment/ExamAttemptRepository.java` — `findByStatusAndExpiresAtBefore(status, Instant)`.
- `service/implementation/ExamServiceImpl.java` — `startAttempt()` (set `expiresAt` bằng
  `Instant.now().plus(...)`), `answer()` (so `Instant.now()` để check hết hạn),
  `autoSubmitExpiredAttempts()` (`@Scheduled` job quét mỗi phút).
- `dto/response/ExamStartResponse.java` — field `expiresAt` (`Instant`).

## 2. Day 5D — Reactions, reply 1 cấp, badge, realtime discussion (`2eef548`, phần backend)

**Mục tiêu:** mở rộng thảo luận (Day 5A) — reaction kiểu Facebook, trả lời comment 1 cấp, hiển thị
huy hiệu giảng viên/admin, đẩy tín hiệu realtime khi có thay đổi, và **lần đầu** kiểm tra quyền truy
cập discussion theo ghi danh (trước đó bất kỳ user đăng nhập nào cũng gọi được API thảo luận của bất
kỳ khoá học nào). **Không có frontend** (Revise_Beginning chưa có frontend) — bỏ `DiscussionPanel.tsx`,
`ReactionBar.tsx`, `ws.ts`, các thay đổi `frontend/`.

**Bảng mới (migration `V13`, `V14`, giữ nguyên nội dung gốc):**
- `post_reactions` (`uuid`, `post_id`, `user_id`, `reaction_type`, `created_at`, `updated_at`,
  `UNIQUE(user_id, post_id)`) — 1 user chỉ 1 reaction/bài, đổi loại là `UPDATE` dòng cũ.
- `comment_reactions` — tương tự, gắn với `comment_id`.
- `post_comments.parent_comment_id` (cột mới, tự tham chiếu) — reply 1 cấp; ràng buộc "chỉ 1 cấp"
  ép ở tầng service (`PostCommentServiceImpl.create()`), không ép được ở DB vì chỉ có 1 đường ghi.

**Endpoint mới:**
| Method | Path | Mô tả |
|---|---|---|
| `PUT` | `/posts/{postUuid}/reactions` | React/đổi loại reaction trên bài viết (upsert) |
| `DELETE` | `/posts/{postUuid}/reactions` | Bỏ reaction |
| `PUT` | `/comments/{commentUuid}/reactions` | React/đổi loại reaction trên bình luận |
| `DELETE` | `/comments/{commentUuid}/reactions` | Bỏ reaction |

`POST /posts/{uuid}/comments` nhận thêm field `parentCommentUuid` (null = top-level).

**Realtime:** topic STOMP mới `/topic/course.{uuid}.discussion` — chỉ đẩy tín hiệu nhẹ
(`DiscussionEventMessage{type, postUuid, commentUuid}`, kiểu `POST_CREATED`/`POST_MODERATED`/
`COMMENT_CREATED`), không mang dữ liệu đầy đủ — client tự gọi lại REST để tránh trùng logic hiển thị
APPROVED-only ở 2 nơi. `StompAuthChannelInterceptor` thêm rule cho topic này: chỉ instructor sở hữu
khoá học / admin / học viên **đã ghi danh** được subscribe (cùng điều kiện với REST, xem dưới).

**Quyền truy cập discussion (mới, siết lại so với Day 5A):** `CoursePostServiceImpl` và
`PostCommentServiceImpl` đều có `assertCanAccessDiscussion()` — chặn `DISCUSSION_ACCESS_DENIED`
(12005) nếu không phải enrolled/owner/admin, áp dụng cho cả `create()` và `list()`.

**ErrorCode mới:** `COMMENT_NOT_FOUND(12003)`, `REPLY_TO_REPLY_NOT_ALLOWED(12004)`,
`DISCUSSION_ACCESS_DENIED(12005)`, `REACTION_NOT_FOUND(13001)` (domain `REACTION (13000)` mới).

**File → hàm chính:**
- `entities/discussion/PostReactionEntity.java`, `CommentReactionEntity.java` (mới),
  `PostCommentEntity.parentComment` (field mới).
- `enums/ReactionType.java` (mới — `LIKE, LOVE, HAHA, WOW, SAD, ANGRY`).
- `repositories/discussion/PostReactionRepository.java`, `CommentReactionRepository.java` (mới) —
  `findBy..._IdAndUser_Id` (upsert lookup), `findBy..._IdIn` (batch cho `list()`).
- `service/interfaces/ReactionService.java` + `Impl` — `reactToPost/unreactToPost`,
  `reactToComment/unreactToComment`, `summarizeForPosts/summarizeForComments` (batch, tránh N+1).
- `controller/ReactionController.java` (mới) — 4 endpoint ở trên.
- `service/implementation/CoursePostServiceImpl.java` — `create()`/`moderate()` thêm
  `publishDiscussionEvent()`, `assertCanAccessDiscussion()`; `list()` gọi
  `reactionService.summarizeForPosts()` batch rồi gắn vào từng `PostResponse`.
- `service/implementation/PostCommentServiceImpl.java` — `create()` nhận `parentCommentUuid`, validate
  đúng 1 cấp, publish discussion event; `list()` batch reaction summary cho comment.
- `mappers/PostMapper.java`/`CommentMapper.java` — overload nhận thêm `ReactionSummaryResponse`,
  tính `isInstructorAuthor`/`isAdminAuthor` ngay trong mapper (so sánh `author.id` với
  `course.instructor.id`, hoặc `author.role == ADMIN`).
- `config/StompAuthChannelInterceptor.java` — tách `handleUrgentTopicSubscribe()`/
  `handleDiscussionTopicSubscribe()`, dùng chung điều kiện enrolled/owner/admin với REST.

## 3. Test

- `ExamServiceImplTest` (17 case, không đổi số lượng — chỉ đổi kiểu `LocalDateTime` → `Instant` ở
  2 chỗ set `expiresAt`).
- `CoursePostServiceImplTest` (9 → 14 case): thêm badge (instructor/admin/student thường), access
  denied (create/list khi không enrolled/owner/admin), verify `messagingTemplate.convertAndSend`
  được gọi đúng topic khi tạo/moderate bài.
- `PostCommentServiceImplTest` (4 → 14 case): thêm badge, reply hợp lệ, reply-vào-reply bị chặn,
  reply vào comment-khác-bài bị chặn, access denied, list vẫn phẳng + đúng thứ tự dù có reply.
- `ReactionServiceImplTest` (8 case, mới): upsert tạo mới/update không trùng dòng, unreact xoá đúng
  dòng/báo lỗi khi chưa react, batch summary gộp đúng số lượng theo loại + xác định đúng reaction
  của chính mình, batch trả rỗng khi danh sách id rỗng (không query).
- `StompAuthChannelInterceptorTest` (9 case, mới): topic discussion cho phép enrolled/owner/admin,
  chặn người không liên quan + chưa xác thực; regression topic urgent cũ (owner/admin cho phép,
  giảng viên khác bị chặn); topic lạ không áp luật nào (không gọi nhầm repository nào).

**Kết quả: 166/166 test backend pass** (32 test mới — ExamServiceImplTest giữ nguyên 17, còn lại
tăng từ 134 trước đó).

## 4. File sẽ commit (stage riêng theo 2 commit)

**5C:**
```
src/main/java/com/ThanhT/Final_project/dto/response/ExamStartResponse.java
src/main/java/com/ThanhT/Final_project/entities/assessment/ExamAttemptEntity.java
src/main/java/com/ThanhT/Final_project/repositories/assessment/ExamAttemptRepository.java
src/main/java/com/ThanhT/Final_project/service/implementation/ExamServiceImpl.java
src/main/resources/db/migration/V12__exam_attempt_expires_at_timezone.sql
src/test/java/com/ThanhT/Final_project/service/ExamServiceImplTest.java
```

**5D:**
```
src/main/java/com/ThanhT/Final_project/config/StompAuthChannelInterceptor.java
src/main/java/com/ThanhT/Final_project/controller/ReactionController.java
src/main/java/com/ThanhT/Final_project/dto/request/CommentCreateRequest.java
src/main/java/com/ThanhT/Final_project/dto/request/ReactionRequest.java
src/main/java/com/ThanhT/Final_project/dto/response/CommentResponse.java
src/main/java/com/ThanhT/Final_project/dto/response/DiscussionEventMessage.java
src/main/java/com/ThanhT/Final_project/dto/response/PostResponse.java
src/main/java/com/ThanhT/Final_project/dto/response/ReactionSummaryResponse.java
src/main/java/com/ThanhT/Final_project/entities/discussion/CommentReactionEntity.java
src/main/java/com/ThanhT/Final_project/entities/discussion/PostCommentEntity.java
src/main/java/com/ThanhT/Final_project/entities/discussion/PostReactionEntity.java
src/main/java/com/ThanhT/Final_project/enums/ReactionType.java
src/main/java/com/ThanhT/Final_project/exception/ErrorCode.java
src/main/java/com/ThanhT/Final_project/mappers/CommentMapper.java
src/main/java/com/ThanhT/Final_project/mappers/PostMapper.java
src/main/java/com/ThanhT/Final_project/repositories/discussion/CommentReactionRepository.java
src/main/java/com/ThanhT/Final_project/repositories/discussion/PostCommentRepository.java
src/main/java/com/ThanhT/Final_project/repositories/discussion/PostReactionRepository.java
src/main/java/com/ThanhT/Final_project/service/implementation/CoursePostServiceImpl.java
src/main/java/com/ThanhT/Final_project/service/implementation/PostCommentServiceImpl.java
src/main/java/com/ThanhT/Final_project/service/implementation/ReactionServiceImpl.java
src/main/java/com/ThanhT/Final_project/service/interfaces/ReactionService.java
src/main/resources/db/migration/V13__post_reactions.sql
src/main/resources/db/migration/V14__comment_parent.sql
src/test/java/com/ThanhT/Final_project/config/StompAuthChannelInterceptorTest.java
src/test/java/com/ThanhT/Final_project/service/CoursePostServiceImplTest.java
src/test/java/com/ThanhT/Final_project/service/PostCommentServiceImplTest.java
src/test/java/com/ThanhT/Final_project/service/ReactionServiceImplTest.java
```

(`NOTES.md` và `notes/Day5C_5D.md` đi kèm 1 trong 2 commit, tuỳ bạn chọn — gợi ý gộp vào commit 5D
vì file note gộp cả 2 phần.)
