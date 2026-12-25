# Day 3A — Lecture quiz, chống tua video, sửa/xoá video, thumbnail S3

> Commit gốc: `93f5976` (Add Module 08: lecture quiz, anti-skip video, video edit/delete, thumbnail
> upload). Migration: `V4__video_progress_integrity.sql` → `V7__course_thumbnail_key.sql`.
> Package: `src/main/java/com/ThanhT/Final_project/`. Chỉ lấy backend, frontend chép sau cùng với các
> ngày khác (như Day 2).

## 1. Bốn mảnh ghép của Module 08

| Mảnh | Vấn đề | Giải pháp |
|---|---|---|
| A | Học viên tua video tới cuối để "xem xong" giả | Giới hạn tốc độ tăng `watchedSeconds` theo thời gian thực đã trôi qua |
| B | Xem lướt không đọng lại gì | Mỗi bài giảng có 1 **quiz nhẹ** sau video, khoá bài **sau** nếu quiz bài **trước** chưa làm |
| C | Giảng viên muốn video cũ (khoá cũ) không bị khoá nghiêm ngặt đột ngột | Cờ `courses.strict_progress_enabled` (mặc định `true`, bật/tắt theo từng khoá) |
| D | Giảng viên cần sửa tên bài / xoá bài / đổi ảnh bìa từ máy tính | `PATCH`/`DELETE` video, `thumbnail_key` + presign giống video (Day 2A) |

---

## 2. Chống tua video (anti-skip) — `CourseVideoServiceImpl.recordProgress`

📂 `entities/enrollment/VideoProgressEntity` (+`lastReportedAt`, `firstPassCompleted`) · migration `V4`, `V6` (phần `strict_progress_enabled` ở bảng `courses`)

### Vì sao không chặn tuyệt đối "không được tua"
Backend **không biết** trình phát đang ở giây nào — chỉ nhận được báo cáo định kỳ (FE gọi mỗi ~8s)
"tôi đã xem tới giây X". Chặn tuyệt đối việc giảm `watchedSeconds` (giống code Day 2A cũ) không đủ:
học viên có thể **mở video, tua ngay tới cuối**, gửi 1 báo cáo `watchedSeconds = 615` — vẫn tăng, vẫn
qua được check cũ.

### Cách chặn — `boundWatchedSeconds()`
Ý tưởng: 1 báo cáo chỉ được tin **tối đa bằng số giây thực đã trôi qua kể từ báo cáo trước** (có
nhân hệ số cho phép tua lùi xem lại hoặc phát 2x, cộng thêm "grace" cho độ trễ mạng):
- **Báo cáo đầu tiên** (`lastReportedAt == null`): chưa có mốc để so → giới hạn cứng
  `FIRST_REPORT_MAX_SECONDS = 15`. Mở video rồi tua ngay tới cuối → báo cáo đầu tiên > 15s bị cắt
  còn tối đa 15.
- **Từ báo cáo thứ 2**: `allowedMax = previous + elapsedSeconds × 2.0 + 10` (giây). Ví dụ: báo cáo
  trước ở giây 40, 8 giây sau gửi báo cáo mới claim giây 400 → `allowed = 40 + 8×2 + 10 = 66` →
  chỉ nhận tối đa 66, không phải 400.
- `Math.max(previous, ...)`: vẫn giữ quy tắc cũ, không cho **lùi** tiến độ.

**Khi course tắt `strictProgressEnabled`**: bỏ hoàn toàn giới hạn tốc độ (học viên được tua tự do),
chỉ còn `Math.max` (vệ sinh dữ liệu cơ bản, không liên quan mức nghiêm ngặt).

### `first_pass_completed` — mở khoá tua vĩnh viễn sau khi đã xem hết 1 lần
Xem hết 1 lần (≥98% duration) ở chế độ strict → set `firstPassCompleted = true`, **không bao giờ
reset về false** — học viên xem lại lần 2 được tua thoải mái. **Bẫy quan trọng (ghi rõ trong code)**:
cờ này **chỉ được set khi đang strict và thật sự đạt ngưỡng** — không được "tiện tay" set `true` chỉ
vì course đang tắt strict, nếu không học viên xem 1 đoạn lúc course tắt strict sẽ **vĩnh viễn** được
mở khoá kể cả sau khi giảng viên **bật lại** strict — ngược với ý định giảng viên. Trạng thái "mở
khoá vì không strict" phải luôn **tính động** (`!strict || firstPassCompleted`), không ghi cứng vào cờ.

---

## 3. Lecture quiz — khoá bài theo tuần tự

📂 `entities/assessment/{LectureQuizEntity,LectureQuizQuestionEntity,QuizAttemptEntity}` ·
`controller/QuizController.java` · `service/implementation/QuizServiceImpl.java` · migration `V5`

### Model dữ liệu
`lecture_quizzes` (1-1 với `course_videos`, `video_id UNIQUE`) → `lecture_quiz_questions` (câu hỏi,
`options` kiểu `JSONB`, `correct_option_index`) → `quiz_attempts` (mỗi lần nộp bài 1 dòng, không giới
hạn số lần làm lại — "phải làm" chứ không "phải đạt điểm").

### 3 endpoint (`QuizController`)
| Endpoint | Ai | Việc |
|---|---|---|
| `PUT /courses/{uuid}/videos/{videoId}/quiz` | Giảng viên sở hữu/Admin | Tạo **hoặc** thay toàn bộ quiz của 1 video (`findByVideoId` có thì sửa, không có thì tạo — upsert); validate `correctOptionIndex < options.size()` |
| `GET /courses/{uuid}/videos/{videoId}/quiz` | Học viên đã ghi danh / chủ khoá | Xem câu hỏi (không có đáp án đúng lộ ra — xem `QuizMapper`) |
| `POST /quizzes/{quizId}/attempts` | Học viên đã ghi danh | Nộp bài, chấm điểm ngay, trả điểm % + đúng/sai từng câu |

### Vì sao được **xem** quiz bất cứ lúc nào nhưng **nộp bài** thì bắt buộc đã xem xong video
`getForViewing()` không check gì thêm ngoài đã ghi danh — cho xem trước câu hỏi không sao.
`submitAttempt()` thì khác: nếu `course.strictProgressEnabled`, bắt buộc
`video_progress.completed == true` cho đúng video đó (`ErrorCode.QUIZ_VIDEO_NOT_WATCHED`) — nếu không
chặn ở đây, học viên vào thẳng video, không xem gì, làm quiz ngay để mở khoá bài kế tiếp (phá vỡ toàn
bộ mục đích "ép xem thật" ở mục 2).

### Khoá tuần tự ở `listForViewing()` — `isVideoLocked()` / `isQuizPending()`
Duyệt danh sách video theo `orderIndex`; gặp video **có quiz mà học viên chưa nộp bài lần nào**
(`!quizAttemptRepository.existsByQuiz_IdAndUser_Id(...)`, không quan tâm điểm số) → bật cờ `locked`
cho **mọi video sau nó**. Video bị khoá: không presign URL phát (`playbackUrl = null`), FE nhận cờ
`locked` riêng trên `CourseVideoResponse` để hiển thị ổ khoá thay vì nút Play.
Chỉ áp dụng khi **có ghi danh** (`enrollmentId != null`) — chủ khoá/admin xem trước không bị khoá.

---

## 4. Sửa / xoá video + thumbnail qua S3

📂 `CourseVideoController`/`CourseVideoServiceImpl` (`updateVideo`, `deleteVideo`) ·
`CourseController`/`CourseServiceImpl` (thumbnail presign) · migration `V7`

### Sửa tiêu đề video — `PATCH`
Chỉ đổi `title`, không đụng `s3Key`/`uploadStatus` — tránh phải làm lại toàn bộ flow presign/complete
của Day 2A cho một thao tác đơn giản.

### Xoá video — `DELETE`, đúng thứ tự FK
`quiz_attempts` (theo quiz) → `lecture_quizzes` (câu hỏi tự xoá theo `orphanRemoval`) →
`video_progress` → chính `course_videos`. **Không xoá object trên S3** — nằm ngoài quyền của
`S3Presigner` (chỉ ký URL, không có quyền `DeleteObject`); object mồ côi trên S3 là đánh đổi chấp
nhận được, không ảnh hưởng tính đúng của dữ liệu ứng dụng (khác với xoá sai thứ tự FK, sẽ vỡ ràng buộc).

### Thumbnail qua S3 — `thumbnail_key` mới, giữ `thumbnail_url` cũ
Trước: `thumbnailUrl` là URL thô gõ tay. Giờ thêm cột `thumbnail_key` (giống `s3Key` của video) —
có giá trị thì backend ưu tiên presign GET từ key này (`CourseServiceImpl.resolveThumbnailUrl`), cho
phép giảng viên upload ảnh từ máy thay vì dán URL. `thumbnail_url` **giữ nguyên, không xoá cột** —
chỉ để tương thích ngược với khoá cũ đã nhập URL thô.

---

## 5. Migration tổng quan (V4 → V7)

| Version | Nội dung |
|---|---|
| V4 | `video_progress.last_reported_at` — mốc thời gian cho `boundWatchedSeconds()` |
| V5 | `video_progress.first_pass_completed` + 3 bảng `lecture_quizzes`/`lecture_quiz_questions`/`quiz_attempts` |
| V6 | `courses.strict_progress_enabled` (mặc định `TRUE` — khoá cũ giữ nguyên mức nghiêm ngặt) |
| V7 | `courses.thumbnail_key` |

## 6. ErrorCode mới

`5011 VIDEO_LOCKED` (403, khoá tuần tự) · dải mới `11000 = quiz/exam`: `11001 QUIZ_NOT_FOUND` ·
`11002 QUIZ_ANSWER_MISMATCH` (số câu trả lời không khớp số câu hỏi) · `11003 QUIZ_VIDEO_NOT_WATCHED`.

## 7. Test (`QuizServiceImplTest` mới 8 case, mở rộng `CourseVideoServiceImplTest` +11, `CourseServiceImplTest` +2)

- Tạo/sửa quiz: validate `correctOptionIndex` vượt quá số lựa chọn → lỗi; upsert đúng (tạo mới vs
  cập nhật quiz đã có).
- Nộp bài: strict + chưa xem video → `QUIZ_VIDEO_NOT_WATCHED`; số câu trả lời lệch → `QUIZ_ANSWER_MISMATCH`;
  chấm điểm đúng theo số câu đúng/tổng.
- Anti-skip: báo cáo đầu tiên vượt `FIRST_REPORT_MAX_SECONDS` bị cắt; báo cáo sau vượt tốc độ cho phép
  bị cắt theo `elapsedSeconds × 2 + 10`; course tắt strict thì không bị cắt tốc độ.
- `listForViewing`: video sau quiz chưa làm bị khoá (`playbackUrl = null`, `locked = true`); chủ khoá
  xem trước không bị khoá dù chưa ghi danh.

## 8. Câu trả lời ngắn khi bảo vệ

- **Chặn tua bằng cách nào nếu backend không biết video đang phát ở giây nào?** — Dựa vào thời gian
  thực giữa 2 lần báo cáo: 1 báo cáo chỉ được tin tối đa bằng số giây đã trôi qua (×2 cho phép tua
  lại/phát nhanh, +10s grace mạng) — tua tới cuối trong tích tắc sẽ bị cắt về đúng mức "xem thật" có
  thể đạt được.
- **Vì sao có cờ bật/tắt nghiêm ngặt theo từng khoá?** — Khoá cũ tạo trước Module 08 không nên bị
  khoá đột ngột theo luật mới; giảng viên chủ động chọn mức độ cho khoá của mình.
- **`first_pass_completed` vì sao một chiều?** — Nếu cho reset theo trạng thái strict hiện tại, học
  viên xem 1 đoạn lúc course tắt strict sẽ vĩnh viễn mở khoá tua kể cả sau khi giảng viên bật lại —
  sai ý định; phải tính động, không ghi cứng.
- **Xoá video có xoá luôn file trên S3 không?** — Không; `S3Presigner` chỉ ký URL, không có quyền
  xoá. Object mồ côi trên S3 chấp nhận được, không ảnh hưởng tính đúng của DB.
